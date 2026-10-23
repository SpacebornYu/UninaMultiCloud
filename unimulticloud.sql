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

