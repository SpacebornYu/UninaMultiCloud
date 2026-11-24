# UninaMultiCloud

Progetto per gli esami di Programmazione Object-Oriented e Basi di Dati (Traccia 1).
Applicativo desktop sviluppato in Java 17 con interfaccia grafica JavaFX e database PostgreSQL.

## Prerequisiti

- JDK 17 o superiore
- Maven 3.8+
- PostgreSQL 14+

## Setup del database

1. Avviare PostgreSQL e creare il database:
   ```bash
   psql -U postgres -c "CREATE DATABASE unimulticloud;"
   ```
   (Se PostgreSQL gira su una porta diversa dalla 5432, ad esempio 5431 con Postgres.app su macOS, aggiungere `-p 5431`).

2. Caricare lo script completo `unimulticloud.sql` (crea schema, tabelle, vincoli, trigger, funzioni, procedure e dati iniziali):
   ```bash
   psql -U postgres -d unimulticloud -f unimulticloud.sql
   ```

## Avvio dell'applicazione

Dalla root del progetto:
```bash
mvn javafx:run
```

Per la connessione al database la classe `Database` prova di default `localhost:5432` (e in fallback `localhost:5431`) con utente `postgres` e password `postgres`. Se sul proprio sistema si usano credenziali o porta diverse, basta impostare le variabili d'ambiente `DB_URL`, `DB_USER` e `DB_PASSWORD`.

## Account di prova

Nel popolamento iniziale sono presenti 6 utenti, tutti con password `password`:
- `mario.rossi` (Mario Rossi)
- `giulia.verdi` (Giulia Verdi)
- `luca.bianchi` (Luca Bianchi)
- `sara.neri` (Sara Neri)
- `paolo.esposito` (Paolo Esposito)
- `anna.russo` (Anna Russo)

## Struttura del codice

Il progetto segue la suddivisione Entity-Boundary-Control (EBC) nel package `it.unina.multicloud`:
- `entity`: record che rappresentano le entità principali (utenti, elementi multimediali, album, playlist, modifiche, amicizie, recensioni, report).
- `control`: controller applicativi e classe `Database` per la connessione JDBC e le chiamate a funzioni (`fn_*`) e procedure (`sp_*`) PostgreSQL.
- `boundary`: schermate JavaFX (`LoginView`, `MainView`, `ElementiView`, `AlbumView`, `PlaylistView`, `PlaylistAltruiView`, `StoricoModificheView`, `AmiciView`, `ReportView`, `RecensioniDialog`) e classi di supporto (`App`, `Ui`, `Logo`).
