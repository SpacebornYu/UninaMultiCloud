package it.unina.multicloud.entity;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Playlist di un altro utente (pubblica oppure condivisa con l'utente loggato)
public record PlaylistVisibile(int id, String nome, String tipo, String proprietarioUsername,
                               long nElementi, double mediaPunteggio, boolean collaborativa,
                               String ultimaModificaUtente, LocalDateTime ultimaModificaData) {

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public String ultimaModificaFormattata() {
        if (ultimaModificaUtente == null || ultimaModificaData == null) {
            return "-";
        }
        return ultimaModificaUtente + " (" + ultimaModificaData.format(FORMATO) + ")";
    }
}
