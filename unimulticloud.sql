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

