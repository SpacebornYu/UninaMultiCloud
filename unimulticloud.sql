-- Script SQL completo per UninaMultiCloud (PostgreSQL 14+)
-- Contiene: creazione schema e tabelle, trigger, funzioni/procedure e popolamento di prova.
-- Esecuzione: psql -U postgres -d unimulticloud -f unimulticloud.sql

DROP SCHEMA IF EXISTS unimulticloud CASCADE;
CREATE SCHEMA unimulticloud;
SET search_path TO unimulticloud;

-- 1. STRUTTURA DELLA BASE DI DATI

-- Utenti registrati
CREATE TABLE utente (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username VARCHAR(30) NOT NULL UNIQUE,
    email VARCHAR(100) NOT NULL UNIQUE CHECK (email LIKE '%_@_%'),
    password_hash CHAR(64) NOT NULL, -- SHA-256 esadecimale
    nome VARCHAR(50) NOT NULL,
    cognome VARCHAR(50) NOT NULL,
    data_registrazione DATE NOT NULL DEFAULT CURRENT_DATE
);

-- Album: raggruppano elementi multimediali dello stesso autore
CREATE TABLE album (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    titolo VARCHAR(100) NOT NULL,
    descrizione TEXT,
    data_creazione DATE NOT NULL DEFAULT CURRENT_DATE,
    copertina VARCHAR(255),
    autore INT NOT NULL REFERENCES utente(id) ON DELETE CASCADE
);

-- Elementi multimediali (audio o video); l'album è opzionale
CREATE TABLE elemento_multimediale (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    titolo VARCHAR(100) NOT NULL,
    tipo VARCHAR(5) NOT NULL CHECK (tipo IN ('audio', 'video')),
    durata_sec INT NOT NULL CHECK (durata_sec > 0),
    descrizione TEXT,
    data_creazione DATE NOT NULL DEFAULT CURRENT_DATE,
    copertina VARCHAR(255),
    autore INT NOT NULL REFERENCES utente(id) ON DELETE CASCADE,
    album INT REFERENCES album(id) ON DELETE SET NULL
);

-- Playlist personali (private, pubbliche o condivise)
CREATE TABLE playlist (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome VARCHAR(100) NOT NULL,
    tipo VARCHAR(10) NOT NULL DEFAULT 'privata'
        CHECK (tipo IN ('privata', 'pubblica', 'condivisa')),
    data_creazione DATE NOT NULL DEFAULT CURRENT_DATE,
    proprietario INT NOT NULL REFERENCES utente(id) ON DELETE CASCADE,
    UNIQUE (proprietario, nome)
);

-- Contenuto delle playlist con posizione d'ordine e data di inserimento
CREATE TABLE playlist_elemento (
    playlist INT NOT NULL REFERENCES playlist(id) ON DELETE CASCADE,
    elemento INT NOT NULL REFERENCES elemento_multimediale(id) ON DELETE CASCADE,
    posizione INT NOT NULL CHECK (posizione > 0),
    data_inserimento TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (playlist, elemento)
);

-- Utenti con cui è condivisa una playlist di tipo 'condivisa'
CREATE TABLE playlist_condivisa_con (
    playlist INT NOT NULL REFERENCES playlist(id) ON DELETE CASCADE,
    utente INT NOT NULL REFERENCES utente(id) ON DELETE CASCADE,
    PRIMARY KEY (playlist, utente)
);

-- Amicizia simmetrica tra utenti, memorizzata con utente1 < utente2 per evitare duplicati
CREATE TABLE amicizia (
    utente1 INT NOT NULL REFERENCES utente(id) ON DELETE CASCADE,
    utente2 INT NOT NULL REFERENCES utente(id) ON DELETE CASCADE,
    data_inizio DATE NOT NULL DEFAULT CURRENT_DATE,
    PRIMARY KEY (utente1, utente2),
    CONSTRAINT ck_amicizia_ordine CHECK (utente1 < utente2)
);

-- Storico delle modifiche effettuate sulle playlist (proprietario e amici collaboratori)
CREATE TABLE modifica_playlist (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    playlist INT NOT NULL REFERENCES playlist(id) ON DELETE CASCADE,
    utente INT NOT NULL REFERENCES utente(id) ON DELETE CASCADE,
    azione VARCHAR(150) NOT NULL,
    data_modifica TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Recensioni: ogni riga si riferisce esattamente a un elemento, un album o una playlist
CREATE TABLE recensione (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    autore INT NOT NULL REFERENCES utente(id) ON DELETE CASCADE,
    punteggio SMALLINT NOT NULL CHECK (punteggio BETWEEN 1 AND 5),
    testo TEXT,
    data_recensione TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    elemento INT REFERENCES elemento_multimediale(id) ON DELETE CASCADE,
    album INT REFERENCES album(id) ON DELETE CASCADE,
    playlist INT REFERENCES playlist(id) ON DELETE CASCADE,
    CONSTRAINT ck_recensione_un_bersaglio CHECK (
        (elemento IS NOT NULL AND album IS NULL AND playlist IS NULL) OR
        (elemento IS NULL AND album IS NOT NULL AND playlist IS NULL) OR
        (elemento IS NULL AND album IS NULL AND playlist IS NOT NULL)
    )
);

-- Indici univoci parziali: impediscono recensioni duplicate dello stesso utente sullo stesso contenuto
CREATE UNIQUE INDEX ux_recensione_elemento ON recensione (autore, elemento) WHERE elemento IS NOT NULL;
CREATE UNIQUE INDEX ux_recensione_album ON recensione (autore, album) WHERE album IS NOT NULL;
CREATE UNIQUE INDEX ux_recensione_playlist ON recensione (autore, playlist) WHERE playlist IS NOT NULL;

-- Indici secondari per le query e i filtri più frequenti
CREATE INDEX ix_elemento_autore ON elemento_multimediale (autore);
CREATE INDEX ix_elemento_album ON elemento_multimediale (album);
CREATE INDEX ix_recensione_elem ON recensione (elemento);
CREATE INDEX ix_playlist_prop ON playlist (proprietario);
CREATE INDEX ix_modifica_playlist ON modifica_playlist (playlist, data_modifica DESC);

-- 2. TRIGGER PER VINCOLI DI DOMINIO

-- T1: un elemento può essere associato solo a un album creato dallo stesso autore
CREATE FUNCTION fn_trg_elemento_album() RETURNS TRIGGER AS $$
BEGIN
    IF NEW.album IS NOT NULL
       AND (SELECT autore FROM album WHERE id = NEW.album) <> NEW.autore THEN
        RAISE EXCEPTION 'L''elemento "%" può appartenere solo ad album dello stesso autore', NEW.titolo;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_elemento_album
BEFORE INSERT OR UPDATE OF album, autore ON elemento_multimediale
FOR EACH ROW EXECUTE FUNCTION fn_trg_elemento_album();

-- T1b: blocca il cambio autore su un album che contiene già elementi di altri utenti
CREATE FUNCTION fn_trg_album_autore() RETURNS TRIGGER AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM elemento_multimediale
               WHERE album = NEW.id AND autore <> NEW.autore) THEN
        RAISE EXCEPTION 'L''album % contiene elementi di altri autori', NEW.id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_album_autore
BEFORE UPDATE OF autore ON album
FOR EACH ROW EXECUTE FUNCTION fn_trg_album_autore();

-- T2: se la posizione non viene passata in inserimento, accoda l'elemento alla fine della playlist
CREATE FUNCTION fn_trg_playlist_posizione() RETURNS TRIGGER AS $$
BEGIN
    IF NEW.posizione IS NULL THEN
        NEW.posizione := COALESCE((SELECT MAX(posizione) FROM playlist_elemento
                                   WHERE playlist = NEW.playlist), 0) + 1;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_playlist_posizione
BEFORE INSERT ON playlist_elemento
FOR EACH ROW EXECUTE FUNCTION fn_trg_playlist_posizione();

-- T3: la tabella playlist_condivisa_con è valida solo per playlist 'condivisa' e mai per il proprietario
CREATE FUNCTION fn_trg_condivisa_con() RETURNS TRIGGER AS $$
DECLARE
    v_tipo VARCHAR(10);
    v_proprietario INT;
BEGIN
    SELECT tipo, proprietario INTO v_tipo, v_proprietario FROM playlist WHERE id = NEW.playlist;
    IF v_tipo <> 'condivisa' THEN
        RAISE EXCEPTION 'La playlist % non è di tipo condivisa', NEW.playlist;
    END IF;
    IF NEW.utente = v_proprietario THEN
        RAISE EXCEPTION 'Il proprietario non può essere destinatario della propria playlist';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_condivisa_con
BEFORE INSERT OR UPDATE ON playlist_condivisa_con
FOR EACH ROW EXECUTE FUNCTION fn_trg_condivisa_con();

-- T3b: quando una playlist passa da 'condivisa' a privata o pubblica, elimina le vecchie condivisioni
CREATE FUNCTION fn_trg_playlist_tipo() RETURNS TRIGGER AS $$
BEGIN
    IF NEW.tipo <> 'condivisa' THEN
        DELETE FROM playlist_condivisa_con WHERE playlist = NEW.id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_playlist_tipo
AFTER UPDATE OF tipo ON playlist
FOR EACH ROW EXECUTE FUNCTION fn_trg_playlist_tipo();

-- T4: controllo sulle recensioni (niente auto-recensioni, niente voti su playlist private o non condivise)
CREATE FUNCTION fn_trg_recensione() RETURNS TRIGGER AS $$
DECLARE
    v_proprietario INT;
    v_tipo VARCHAR(10);
BEGIN
    IF NEW.elemento IS NOT NULL THEN
        SELECT autore INTO v_proprietario FROM elemento_multimediale WHERE id = NEW.elemento;
    ELSIF NEW.album IS NOT NULL THEN
        SELECT autore INTO v_proprietario FROM album WHERE id = NEW.album;
    ELSE
        SELECT proprietario, tipo INTO v_proprietario, v_tipo FROM playlist WHERE id = NEW.playlist;
        IF v_tipo = 'privata' THEN
            RAISE EXCEPTION 'Le playlist private non possono essere recensite';
        END IF;
        IF v_tipo = 'condivisa' AND NOT EXISTS (
               SELECT 1 FROM playlist_condivisa_con
               WHERE playlist = NEW.playlist AND utente = NEW.autore)
           AND v_proprietario <> NEW.autore THEN
            RAISE EXCEPTION 'La playlist condivisa non è accessibile a questo utente';
        END IF;
    END IF;

    IF v_proprietario = NEW.autore THEN
        RAISE EXCEPTION 'Non è possibile recensire i propri contenuti';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_recensione
BEFORE INSERT OR UPDATE ON recensione
FOR EACH ROW EXECUTE FUNCTION fn_trg_recensione();

-- Verifica se un utente ha il permesso di modificare una playlist:
-- proprietario, oppure amico del proprietario con cui la playlist è condivisa
CREATE FUNCTION fn_puo_modificare_playlist(p_utente INT, p_playlist INT)
RETURNS BOOLEAN LANGUAGE sql STABLE AS $$
    SELECT EXISTS (
        SELECT 1
        FROM playlist p
        WHERE p.id = p_playlist
          AND (
              p.proprietario = p_utente
              OR (
                  p.tipo = 'condivisa'
                  AND EXISTS (
                      SELECT 1 FROM playlist_condivisa_con c
                      WHERE c.playlist = p.id AND c.utente = p_utente
                  )
                  AND EXISTS (
                      SELECT 1 FROM amicizia a
                      WHERE a.utente1 = LEAST(p.proprietario, p_utente)
                        AND a.utente2 = GREATEST(p.proprietario, p_utente)
                  )
              )
          )
    );
$$;

-- T5: solo proprietario o amici abilitati possono inserire voci nello storico modifiche
CREATE FUNCTION fn_trg_modifica_playlist() RETURNS TRIGGER AS $$
BEGIN
    IF NOT fn_puo_modificare_playlist(NEW.utente, NEW.playlist) THEN
        RAISE EXCEPTION 'Solo il proprietario o un amico abilitato sulla playlist condivisa può modificarla';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_modifica_playlist
BEFORE INSERT OR UPDATE ON modifica_playlist
FOR EACH ROW EXECUTE FUNCTION fn_trg_modifica_playlist();

-- 3. FUNZIONI E STORED PROCEDURE

-- Autenticazione: restituisce i dati utente se username e password corrispondono
CREATE FUNCTION fn_autentica(p_username VARCHAR, p_password VARCHAR)
RETURNS TABLE (id INT, username VARCHAR, nome VARCHAR, cognome VARCHAR)
LANGUAGE sql STABLE AS $$
    SELECT u.id, u.username, u.nome, u.cognome
    FROM utente u
    WHERE u.username = p_username
      AND u.password_hash = encode(sha256(convert_to(p_password, 'UTF8')), 'hex');
$$;

-- Caricamento di un nuovo elemento multimediale
CREATE FUNCTION fn_carica_elemento(p_autore INT, p_titolo VARCHAR, p_tipo VARCHAR,
                                   p_durata INT, p_descrizione TEXT,
                                   p_copertina VARCHAR, p_album INT)
RETURNS INT LANGUAGE plpgsql AS $$
DECLARE
    v_id INT;
BEGIN
    INSERT INTO elemento_multimediale (titolo, tipo, durata_sec, descrizione, copertina, autore, album)
    VALUES (p_titolo, p_tipo, p_durata, p_descrizione, p_copertina, p_autore, p_album)
    RETURNING id INTO v_id;
    RETURN v_id;
END;
$$;

-- Assegna un elemento a un album (o lo rimuove passando NULL); consentito solo all'autore
CREATE PROCEDURE sp_assegna_album(p_utente INT, p_elemento INT, p_album INT)
LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM elemento_multimediale WHERE id = p_elemento AND autore = p_utente) THEN
        RAISE EXCEPTION 'Solo l''autore può modificare l''elemento';
    END IF;
    UPDATE elemento_multimediale SET album = p_album WHERE id = p_elemento;
END;
$$;

-- Elenco elementi con filtri opzionali per autore e tipo di playlist visibile all'utente
CREATE FUNCTION fn_elenco_elementi(p_utente INT, p_autore INT DEFAULT NULL,
                                   p_tipo_playlist VARCHAR DEFAULT NULL)
RETURNS TABLE (id INT, titolo VARCHAR, tipo VARCHAR, durata_sec INT, descrizione TEXT,
               data_creazione DATE, autore_id INT, autore_username VARCHAR,
               album_titolo VARCHAR, media_punteggio NUMERIC, n_recensioni BIGINT)
LANGUAGE sql STABLE AS $$
    SELECT e.id, e.titolo, e.tipo, e.durata_sec, e.descrizione, e.data_creazione,
           u.id, u.username, a.titolo,
           ROUND(AVG(r.punteggio), 2), COUNT(r.id)
    FROM elemento_multimediale e
    JOIN utente u ON u.id = e.autore
    LEFT JOIN album a ON a.id = e.album
    LEFT JOIN recensione r ON r.elemento = e.id
    WHERE (p_autore IS NULL OR e.autore = p_autore)
      AND (p_tipo_playlist IS NULL OR EXISTS (
            SELECT 1
            FROM playlist_elemento pe
            JOIN playlist p ON p.id = pe.playlist
            WHERE pe.elemento = e.id
              AND p.tipo = p_tipo_playlist
              AND (p.tipo = 'pubblica'
                   OR p.proprietario = p_utente
                   OR EXISTS (SELECT 1 FROM playlist_condivisa_con c
                              WHERE c.playlist = p.id AND c.utente = p_utente))))
    GROUP BY e.id, u.id, a.id
    ORDER BY e.titolo;
$$;

-- Creazione e consultazione album
CREATE FUNCTION fn_crea_album(p_autore INT, p_titolo VARCHAR, p_descrizione TEXT, p_copertina VARCHAR)
RETURNS INT LANGUAGE plpgsql AS $$
DECLARE
    v_id INT;
BEGIN
    INSERT INTO album (titolo, descrizione, copertina, autore)
    VALUES (p_titolo, p_descrizione, p_copertina, p_autore)
    RETURNING id INTO v_id;
    RETURN v_id;
END;
$$;

CREATE FUNCTION fn_elenco_album(p_autore INT DEFAULT NULL)
RETURNS TABLE (id INT, titolo VARCHAR, descrizione TEXT, data_creazione DATE,
               autore_id INT, autore_username VARCHAR, n_elementi BIGINT, media_punteggio NUMERIC)
LANGUAGE sql STABLE AS $$
    SELECT a.id, a.titolo, a.descrizione, a.data_creazione, u.id, u.username,
           (SELECT COUNT(*) FROM elemento_multimediale e WHERE e.album = a.id),
           (SELECT ROUND(AVG(r.punteggio), 2) FROM recensione r WHERE r.album = a.id)
    FROM album a
    JOIN utente u ON u.id = a.autore
    WHERE p_autore IS NULL OR a.autore = p_autore
    ORDER BY a.titolo;
$$;

-- Creazione playlist e inserimento della prima voce nello storico modifiche
CREATE FUNCTION fn_crea_playlist(p_proprietario INT, p_nome VARCHAR, p_tipo VARCHAR)
RETURNS INT LANGUAGE plpgsql AS $$
DECLARE
    v_id INT;
BEGIN
    INSERT INTO playlist (nome, tipo, proprietario)
    VALUES (p_nome, p_tipo, p_proprietario)
    RETURNING id INTO v_id;
    INSERT INTO modifica_playlist (playlist, utente, azione)
    VALUES (v_id, p_proprietario, 'Creazione playlist');
    RETURN v_id;
END;
$$;

-- Playlist di proprietà dell'utente con conteggio elementi e ultima modifica registrata
CREATE FUNCTION fn_playlist_proprie(p_utente INT)
RETURNS TABLE (id INT, nome VARCHAR, tipo VARCHAR, data_creazione DATE, n_elementi BIGINT,
               ultima_modifica_utente VARCHAR, ultima_modifica_data TIMESTAMP)
LANGUAGE sql STABLE AS $$
    SELECT p.id, p.nome, p.tipo, p.data_creazione,
           (SELECT COUNT(*) FROM playlist_elemento pe WHERE pe.playlist = p.id),
           (SELECT u.username FROM modifica_playlist m JOIN utente u ON u.id = m.utente
            WHERE m.playlist = p.id ORDER BY m.data_modifica DESC, m.id DESC LIMIT 1),
           (SELECT m.data_modifica FROM modifica_playlist m
            WHERE m.playlist = p.id ORDER BY m.data_modifica DESC, m.id DESC LIMIT 1)
    FROM playlist p
    WHERE p.proprietario = p_utente
    ORDER BY p.nome;
$$;

-- Tutte le playlist modificabili dall'utente (proprie e condivise da amici)
CREATE FUNCTION fn_playlist_modificabili(p_utente INT)
RETURNS TABLE (id INT, nome VARCHAR, tipo VARCHAR, data_creazione DATE, n_elementi BIGINT,
               ultima_modifica_utente VARCHAR, ultima_modifica_data TIMESTAMP)
LANGUAGE sql STABLE AS $$
    SELECT p.id,
           CASE WHEN p.proprietario = p_utente THEN p.nome
                ELSE p.nome || ' (@' || u.username || ')' END,
           p.tipo, p.data_creazione,
           (SELECT COUNT(*) FROM playlist_elemento pe WHERE pe.playlist = p.id),
           (SELECT um.username FROM modifica_playlist m JOIN utente um ON um.id = m.utente
            WHERE m.playlist = p.id ORDER BY m.data_modifica DESC, m.id DESC LIMIT 1),
           (SELECT m.data_modifica FROM modifica_playlist m
            WHERE m.playlist = p.id ORDER BY m.data_modifica DESC, m.id DESC LIMIT 1)
    FROM playlist p
    JOIN utente u ON u.id = p.proprietario
    WHERE fn_puo_modificare_playlist(p_utente, p.id)
    ORDER BY (p.proprietario = p_utente) DESC, p.nome;
$$;

-- Contenuto ordinato di una playlist
CREATE FUNCTION fn_contenuto_playlist(p_playlist INT)
RETURNS TABLE (elemento_id INT, posizione INT, titolo VARCHAR, tipo VARCHAR,
               durata_sec INT, autore_username VARCHAR)
LANGUAGE sql STABLE AS $$
    SELECT e.id, pe.posizione, e.titolo, e.tipo, e.durata_sec, u.username
    FROM playlist_elemento pe
    JOIN elemento_multimediale e ON e.id = pe.elemento
    JOIN utente u ON u.id = e.autore
    WHERE pe.playlist = p_playlist
    ORDER BY pe.posizione;
$$;

-- Inserimento di un elemento in playlist (proprietario o amico collaboratore)
CREATE PROCEDURE sp_aggiungi_a_playlist(p_utente INT, p_playlist INT, p_elemento INT)
LANGUAGE plpgsql AS $$
DECLARE
    v_titolo VARCHAR(100);
BEGIN
    IF NOT fn_puo_modificare_playlist(p_utente, p_playlist) THEN
        RAISE EXCEPTION 'Solo il proprietario o un amico abilitato sulla playlist condivisa può modificare la playlist';
    END IF;
    IF EXISTS (SELECT 1 FROM playlist_elemento WHERE playlist = p_playlist AND elemento = p_elemento) THEN
        RAISE EXCEPTION 'L''elemento è già presente nella playlist';
    END IF;
    SELECT titolo INTO v_titolo FROM elemento_multimediale WHERE id = p_elemento;
    INSERT INTO playlist_elemento (playlist, elemento, posizione) VALUES (p_playlist, p_elemento, NULL);
    INSERT INTO modifica_playlist (playlist, utente, azione)
    VALUES (p_playlist, p_utente, 'Aggiunto: ' || v_titolo);
END;
$$;

-- Rimozione di un elemento dalla playlist con ricompattamento delle posizioni successive
CREATE PROCEDURE sp_rimuovi_da_playlist(p_utente INT, p_playlist INT, p_elemento INT)
LANGUAGE plpgsql AS $$
DECLARE
    v_pos INT;
    v_titolo VARCHAR(100);
BEGIN
    IF NOT fn_puo_modificare_playlist(p_utente, p_playlist) THEN
        RAISE EXCEPTION 'Solo il proprietario o un amico abilitato sulla playlist condivisa può modificare la playlist';
    END IF;
    SELECT titolo INTO v_titolo FROM elemento_multimediale WHERE id = p_elemento;
    DELETE FROM playlist_elemento
    WHERE playlist = p_playlist AND elemento = p_elemento
    RETURNING posizione INTO v_pos;
    IF v_pos IS NOT NULL THEN
        UPDATE playlist_elemento SET posizione = posizione - 1
        WHERE playlist = p_playlist AND posizione > v_pos;
        INSERT INTO modifica_playlist (playlist, utente, azione)
        VALUES (p_playlist, p_utente, 'Rimosso: ' || v_titolo);
    END IF;
END;
$$;

-- Spostamento di un elemento in una nuova posizione nella playlist
CREATE PROCEDURE sp_sposta_in_playlist(p_utente INT, p_playlist INT, p_elemento INT, p_nuova_pos INT)
LANGUAGE plpgsql AS $$
DECLARE
    v_vecchia_pos INT;
    v_max_pos INT;
    v_titolo VARCHAR(100);
BEGIN
    IF NOT fn_puo_modificare_playlist(p_utente, p_playlist) THEN
        RAISE EXCEPTION 'Solo il proprietario o un amico abilitato sulla playlist condivisa può modificare la playlist';
    END IF;
    SELECT posizione INTO v_vecchia_pos
    FROM playlist_elemento
    WHERE playlist = p_playlist AND elemento = p_elemento;
    IF v_vecchia_pos IS NULL THEN
        RAISE EXCEPTION 'L''elemento selezionato non è presente nella playlist';
    END IF;
    SELECT MAX(posizione) INTO v_max_pos FROM playlist_elemento WHERE playlist = p_playlist;
    IF p_nuova_pos < 1 OR p_nuova_pos > v_max_pos OR p_nuova_pos = v_vecchia_pos THEN
        RETURN;
    END IF;
    IF p_nuova_pos < v_vecchia_pos THEN
        UPDATE playlist_elemento SET posizione = posizione + 1
        WHERE playlist = p_playlist AND posizione >= p_nuova_pos AND posizione < v_vecchia_pos;
    ELSE
        UPDATE playlist_elemento SET posizione = posizione - 1
        WHERE playlist = p_playlist AND posizione > v_vecchia_pos AND posizione <= p_nuova_pos;
    END IF;
    UPDATE playlist_elemento SET posizione = p_nuova_pos
    WHERE playlist = p_playlist AND elemento = p_elemento;
    SELECT titolo INTO v_titolo FROM elemento_multimediale WHERE id = p_elemento;
    INSERT INTO modifica_playlist (playlist, utente, azione)
    VALUES (p_playlist, p_utente, 'Spostato in pos. ' || p_nuova_pos || ': ' || v_titolo);
END;
$$;

-- Modifica nome e visibilità della playlist (solo proprietario)
CREATE PROCEDURE sp_modifica_playlist(p_utente INT, p_playlist INT, p_nome VARCHAR, p_tipo VARCHAR)
LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM playlist WHERE id = p_playlist AND proprietario = p_utente) THEN
        RAISE EXCEPTION 'Solo il proprietario può modificare nome e visibilità della playlist';
    END IF;
    UPDATE playlist SET nome = p_nome, tipo = p_tipo WHERE id = p_playlist;
    INSERT INTO modifica_playlist (playlist, utente, azione)
    VALUES (p_playlist, p_utente, 'Modificata playlist (' || p_nome || ', ' || p_tipo || ')');
END;
$$;

-- Cronologia completa delle modifiche di una playlist
CREATE FUNCTION fn_modifiche_playlist(p_playlist INT)
RETURNS TABLE (utente_username VARCHAR, azione VARCHAR, data_modifica TIMESTAMP)
LANGUAGE sql STABLE AS $$
    SELECT u.username, m.azione, m.data_modifica
    FROM modifica_playlist m
    JOIN utente u ON u.id = m.utente
    WHERE m.playlist = p_playlist
    ORDER BY m.data_modifica DESC, m.id DESC;
$$;

CREATE PROCEDURE sp_elimina_playlist(p_utente INT, p_playlist INT)
LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM playlist WHERE id = p_playlist AND proprietario = p_utente) THEN
        RAISE EXCEPTION 'Solo il proprietario può eliminare la playlist';
    END IF;
    DELETE FROM playlist WHERE id = p_playlist;
END;
$$;

CREATE PROCEDURE sp_condividi_playlist(p_utente INT, p_playlist INT, p_destinatario INT)
LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM playlist WHERE id = p_playlist AND proprietario = p_utente) THEN
        RAISE EXCEPTION 'Solo il proprietario può condividere la playlist';
    END IF;
    INSERT INTO playlist_condivisa_con (playlist, utente) VALUES (p_playlist, p_destinatario)
    ON CONFLICT DO NOTHING;
END;
$$;

-- Playlist di altri utenti accessibili all'utente loggato (pubbliche o condivise con lui)
CREATE FUNCTION fn_playlist_visibili(p_utente INT)
RETURNS TABLE (id INT, nome VARCHAR, tipo VARCHAR, proprietario_username VARCHAR,
               n_elementi BIGINT, media_punteggio NUMERIC, collaborativa BOOLEAN,
               ultima_modifica_utente VARCHAR, ultima_modifica_data TIMESTAMP)
LANGUAGE sql STABLE AS $$
    SELECT p.id, p.nome, p.tipo, u.username,
           (SELECT COUNT(*) FROM playlist_elemento pe WHERE pe.playlist = p.id),
           (SELECT ROUND(AVG(r.punteggio), 2) FROM recensione r WHERE r.playlist = p.id),
           fn_puo_modificare_playlist(p_utente, p.id),
           (SELECT um.username FROM modifica_playlist m JOIN utente um ON um.id = m.utente
            WHERE m.playlist = p.id ORDER BY m.data_modifica DESC, m.id DESC LIMIT 1),
           (SELECT m.data_modifica FROM modifica_playlist m
            WHERE m.playlist = p.id ORDER BY m.data_modifica DESC, m.id DESC LIMIT 1)
    FROM playlist p
    JOIN utente u ON u.id = p.proprietario
    WHERE p.proprietario <> p_utente
      AND (p.tipo = 'pubblica'
           OR (p.tipo = 'condivisa' AND EXISTS (SELECT 1 FROM playlist_condivisa_con c
                                                WHERE c.playlist = p.id AND c.utente = p_utente)))
    ORDER BY p.nome;
$$;

-- Gestione amicizie
CREATE PROCEDURE sp_crea_amicizia(p_a INT, p_b INT)
LANGUAGE plpgsql AS $$
BEGIN
    IF p_a = p_b THEN
        RAISE EXCEPTION 'Un utente non può essere amico di se stesso';
    END IF;
    INSERT INTO amicizia (utente1, utente2) VALUES (LEAST(p_a, p_b), GREATEST(p_a, p_b))
    ON CONFLICT DO NOTHING;
END;
$$;

CREATE FUNCTION fn_amici(p_utente INT)
RETURNS TABLE (id INT, username VARCHAR, nome VARCHAR, cognome VARCHAR, data_inizio DATE)
LANGUAGE sql STABLE AS $$
    SELECT u.id, u.username, u.nome, u.cognome, a.data_inizio
    FROM amicizia a
    JOIN utente u ON u.id = CASE WHEN a.utente1 = p_utente THEN a.utente2 ELSE a.utente1 END
    WHERE p_utente IN (a.utente1, a.utente2)
    ORDER BY u.username;
$$;

CREATE PROCEDURE sp_rimuovi_amicizia(p_a INT, p_b INT)
LANGUAGE plpgsql AS $$
BEGIN
    DELETE FROM amicizia WHERE utente1 = LEAST(p_a, p_b) AND utente2 = GREATEST(p_a, p_b);
END;
$$;

-- Inserimento e lettura recensioni (elementi, album, playlist)
CREATE PROCEDURE sp_recensisci_elemento(p_utente INT, p_elemento INT, p_punteggio INT, p_testo TEXT)
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO recensione (autore, punteggio, testo, elemento)
    VALUES (p_utente, p_punteggio, p_testo, p_elemento);
END;
$$;

CREATE PROCEDURE sp_recensisci_album(p_utente INT, p_album INT, p_punteggio INT, p_testo TEXT)
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO recensione (autore, punteggio, testo, album)
    VALUES (p_utente, p_punteggio, p_testo, p_album);
END;
$$;

CREATE PROCEDURE sp_recensisci_playlist(p_utente INT, p_playlist INT, p_punteggio INT, p_testo TEXT)
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO recensione (autore, punteggio, testo, playlist)
    VALUES (p_utente, p_punteggio, p_testo, p_playlist);
END;
$$;

CREATE FUNCTION fn_recensioni_elemento(p_elemento INT)
RETURNS TABLE (autore_username VARCHAR, punteggio SMALLINT, testo TEXT, data_recensione TIMESTAMP)
LANGUAGE sql STABLE AS $$
    SELECT u.username, r.punteggio, r.testo, r.data_recensione
    FROM recensione r
    JOIN utente u ON u.id = r.autore
    WHERE r.elemento = p_elemento
    ORDER BY r.data_recensione DESC;
$$;

CREATE FUNCTION fn_recensioni_album(p_album INT)
RETURNS TABLE (autore_username VARCHAR, punteggio SMALLINT, testo TEXT, data_recensione TIMESTAMP)
LANGUAGE sql STABLE AS $$
    SELECT u.username, r.punteggio, r.testo, r.data_recensione
    FROM recensione r
    JOIN utente u ON u.id = r.autore
    WHERE r.album = p_album
    ORDER BY r.data_recensione DESC;
$$;

CREATE FUNCTION fn_recensioni_playlist(p_playlist INT)
RETURNS TABLE (autore_username VARCHAR, punteggio SMALLINT, testo TEXT, data_recensione TIMESTAMP)
LANGUAGE sql STABLE AS $$
    SELECT u.username, r.punteggio, r.testo, r.data_recensione
    FROM recensione r
    JOIN utente u ON u.id = r.autore
    WHERE r.playlist = p_playlist
    ORDER BY r.data_recensione DESC;
$$;

-- Report utente: numero di elementi pubblicati, album creati, playlist possedute
-- e numero medio di recensioni ricevute per singolo elemento
CREATE FUNCTION fn_report_utente(p_utente INT)
RETURNS TABLE (n_brani BIGINT, n_album BIGINT, n_playlist BIGINT, media_recensioni NUMERIC)
LANGUAGE sql STABLE AS $$
    SELECT (SELECT COUNT(*) FROM elemento_multimediale WHERE autore = p_utente),
           (SELECT COUNT(*) FROM album WHERE autore = p_utente),
           (SELECT COUNT(*) FROM playlist WHERE proprietario = p_utente),
           COALESCE((SELECT ROUND(COUNT(r.id)::NUMERIC / NULLIF(COUNT(DISTINCT e.id), 0), 2)
                     FROM elemento_multimediale e
                     LEFT JOIN recensione r ON r.elemento = e.id
                     WHERE e.autore = p_utente), 0);
$$;

-- Elenco utenti per i filtri dell'interfaccia
CREATE FUNCTION fn_elenco_utenti()
RETURNS TABLE (id INT, username VARCHAR)
LANGUAGE sql STABLE AS $$
    SELECT id, username FROM utente ORDER BY username;
$$;

-- 4. POPOLAMENTO INIZIALE
-- Tutti gli utenti di prova hanno password "password"

INSERT INTO utente (username, email, password_hash, nome, cognome) VALUES
 ('mario.rossi', 'mario.rossi@studenti.unina.it', encode(sha256(convert_to('password','UTF8')),'hex'), 'Mario', 'Rossi'),
 ('giulia.verdi', 'giulia.verdi@studenti.unina.it', encode(sha256(convert_to('password','UTF8')),'hex'), 'Giulia', 'Verdi'),
 ('luca.bianchi', 'luca.bianchi@studenti.unina.it', encode(sha256(convert_to('password','UTF8')),'hex'), 'Luca', 'Bianchi'),
 ('sara.neri', 'sara.neri@studenti.unina.it', encode(sha256(convert_to('password','UTF8')),'hex'), 'Sara', 'Neri'),
 ('paolo.esposito', 'paolo.esposito@studenti.unina.it', encode(sha256(convert_to('password','UTF8')),'hex'), 'Paolo', 'Esposito'),
 ('anna.russo', 'anna.russo@studenti.unina.it', encode(sha256(convert_to('password','UTF8')),'hex'), 'Anna', 'Russo');

INSERT INTO album (titolo, descrizione, copertina, autore) VALUES
 ('Notti Napoletane', 'Raccolta di brani ispirati al golfo', 'covers/notti.jpg', 1),
 ('Lezioni di Algoritmi', 'Registrazioni delle lezioni di algoritmi', 'covers/algo.jpg', 2),
 ('Viaggi in Video', 'Riprese di viaggio in alta risoluzione', 'covers/viaggi.jpg', 3),
 ('Beat da Studio', 'Basi lo-fi per concentrarsi', 'covers/beat.jpg', 4);

INSERT INTO elemento_multimediale (titolo, tipo, durata_sec, descrizione, autore, album) VALUES
 ('Alba sul Golfo', 'audio', 215, 'Brano strumentale', 1, 1),
 ('Vesuvio Blues', 'audio', 243, 'Blues con armonica', 1, 1),
 ('Tarantella Elettrica', 'audio', 198, 'Tarantella in chiave elettronica', 1, 1),
 ('Ordinamento: Quicksort', 'audio', 1320, 'Lezione sul quicksort', 2, 2),
 ('Grafi e Visite', 'audio', 1485, 'BFS e DFS', 2, 2),
 ('Complessità Asintotica', 'audio', 1210, 'Notazione O, Omega, Theta', 2, 2),
 ('Capri in 4K', 'video', 312, 'Giro dell''isola', 3, 3),
 ('Dolomiti Time-lapse', 'video', 187, 'Alba sulle Dolomiti', 3, 3),
 ('Lo-fi per Studiare', 'audio', 3600, 'Un''ora di beat rilassanti', 4, 4),
 ('Beat Mattutino', 'audio', 204, 'Per iniziare la giornata', 4, 4),
 ('Making of Vesuvio Blues', 'video', 540, 'Dietro le quinte', 1, NULL),
 ('Tutorial SQL Join', 'video', 960, 'Tutti i tipi di join', 2, NULL),
 ('Jingle Unina', 'audio', 35, 'Sigla della radio di ateneo', 5, NULL),
 ('Intervista Radio Campus', 'audio', 1800, 'Intervista al rettore', 5, NULL),
 ('Corto Universitario', 'video', 780, 'Cortometraggio studentesco', 6, NULL),
 ('Chitarra Acustica Live', 'video', 420, 'Esibizione dal vivo', 3, NULL);

INSERT INTO playlist (nome, tipo, proprietario) VALUES
 ('Studio Pomeridiano', 'pubblica', 1),
 ('Musica Napoli', 'pubblica', 1),
 ('Ripasso Esame', 'condivisa', 2),
 ('Preferiti Privati', 'privata', 3),
 ('Mix Gruppo Progetto', 'condivisa', 4),
 ('Podcast e Interviste', 'pubblica', 5),
 ('Video Corti', 'pubblica', 6),
 ('Relax Serale', 'privata', 1);

INSERT INTO playlist_condivisa_con (playlist, utente) VALUES
 (3, 1), (3, 3), (5, 2), (5, 5);

INSERT INTO playlist_elemento (playlist, elemento) VALUES
 (1, 9), (1, 10), (1, 4),
 (2, 1), (2, 2), (2, 3),
 (3, 4), (3, 5), (3, 6), (3, 12),
 (4, 7), (4, 8), (4, 16),
 (5, 9), (5, 10), (5, 1),
 (6, 14), (6, 13),
 (7, 15), (7, 11),
 (8, 9), (8, 2);

CALL sp_crea_amicizia(1, 2);
CALL sp_crea_amicizia(1, 3);
CALL sp_crea_amicizia(2, 3);
CALL sp_crea_amicizia(2, 4);
CALL sp_crea_amicizia(4, 5);
CALL sp_crea_amicizia(5, 6);
CALL sp_crea_amicizia(1, 6);

-- Storico iniziale delle modifiche alle playlist
INSERT INTO modifica_playlist (playlist, utente, azione, data_modifica) VALUES
 (1, 1, 'Creazione playlist', CURRENT_TIMESTAMP - INTERVAL '5 days'),
 (2, 1, 'Creazione playlist', CURRENT_TIMESTAMP - INTERVAL '4 days'),
 (3, 2, 'Creazione playlist', CURRENT_TIMESTAMP - INTERVAL '3 days'),
 (3, 1, 'Aggiunto: Tutorial SQL Join', CURRENT_TIMESTAMP - INTERVAL '2 days'),
 (3, 3, 'Aggiunto: Complessità Asintotica', CURRENT_TIMESTAMP - INTERVAL '1 day'),
 (4, 3, 'Creazione playlist', CURRENT_TIMESTAMP - INTERVAL '3 days'),
 (5, 4, 'Creazione playlist', CURRENT_TIMESTAMP - INTERVAL '2 days'),
 (5, 2, 'Aggiunto: Alba sul Golfo', CURRENT_TIMESTAMP - INTERVAL '12 hours'),
 (6, 5, 'Creazione playlist', CURRENT_TIMESTAMP - INTERVAL '2 days'),
 (7, 6, 'Creazione playlist', CURRENT_TIMESTAMP - INTERVAL '1 day'),
 (8, 1, 'Creazione playlist', CURRENT_TIMESTAMP - INTERVAL '1 day');

-- Recensioni su elementi
INSERT INTO recensione (autore, punteggio, testo, elemento) VALUES
 (2, 5, 'Bellissima, mi ricorda casa', 1),
 (3, 4, 'Atmosfera perfetta', 1),
 (4, 5, 'La riascolto spesso', 1),
 (5, 3, 'Carina ma un po'' ripetitiva', 1),
 (4, 4, 'Ottimo blues', 2),
 (1, 5, 'Spiegazione chiarissima', 4),
 (3, 4, 'Utile per l''esame', 4),
 (4, 4, 'Ben strutturata', 4),
 (6, 5, 'La migliore sul tema', 4),
 (1, 4, 'Buon ripasso dei grafi', 5),
 (1, 4, 'Completa', 6),
 (2, 5, 'Immagini spettacolari', 7),
 (1, 4, 'Bel montaggio', 7),
 (4, 5, 'Da vedere', 7),
 (2, 5, 'Perfetta per studiare', 9),
 (3, 4, 'Rilassante', 9),
 (5, 4, 'Mi aiuta a concentrarmi', 9),
 (5, 3, 'Niente di speciale', 10),
 (1, 5, 'Tutorial perfetto', 12),
 (3, 5, 'Finalmente ho capito i join', 12),
 (6, 3, 'Breve ma efficace', 13),
 (1, 4, 'Intervista interessante', 14),
 (2, 4, 'Ben girato', 15);

-- Recensioni su album
INSERT INTO recensione (autore, punteggio, testo, album) VALUES
 (2, 5, 'Album coerente e curato', 1),
 (3, 4, 'Bel lavoro', 1),
 (1, 5, 'Serie di lezioni ottima', 2),
 (5, 4, 'Ottima selezione', 4);

-- Recensioni su playlist pubbliche o condivise
INSERT INTO recensione (autore, punteggio, testo, playlist) VALUES
 (2, 5, 'Perfetta per lo studio', 1),
 (3, 4, 'Bella raccolta', 2),
 (1, 4, 'Utile per il ripasso', 3),
 (3, 5, 'Salvata!', 3),
 (5, 4, 'Ottimo mix', 5),
 (2, 5, 'Bellissimo mix', 5),
 (4, 4, 'Interessanti', 6);
