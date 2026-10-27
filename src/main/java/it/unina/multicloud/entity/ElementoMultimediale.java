package it.unina.multicloud.entity;

import java.time.LocalDate;

public record ElementoMultimediale(int id, String titolo, String tipo, int durataSec,
                                   String descrizione, LocalDate dataCreazione,
                                   int autoreId, String autoreUsername, String albumTitolo,
                                   double mediaPunteggio, long nRecensioni) {

    public String durataFormattata() {
        return String.format("%d:%02d", durataSec / 60, durataSec % 60);
    }

    @Override
    public String toString() {
        return titolo + " (" + autoreUsername + ")";
    }
}
