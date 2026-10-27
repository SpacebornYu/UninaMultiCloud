package it.unina.multicloud.entity;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public record ModificaPlaylist(String utenteUsername, String azione, LocalDateTime dataModifica) {

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public String dataFormattata() {
        return dataModifica == null ? "-" : dataModifica.format(FORMATO);
    }
}
