package it.unina.multicloud.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public record Playlist(int id, String nome, String tipo, LocalDate dataCreazione, long nElementi,
                       String ultimaModificaUtente, LocalDateTime ultimaModificaData) {

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public String ultimaModificaFormattata() {
        if (ultimaModificaUtente == null || ultimaModificaData == null) {
            return "-";
        }
        return ultimaModificaUtente + " (" + ultimaModificaData.format(FORMATO) + ")";
    }

    @Override
    public String toString() {
        return nome + " [" + tipo + "]";
    }
}
