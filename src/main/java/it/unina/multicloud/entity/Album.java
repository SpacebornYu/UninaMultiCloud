package it.unina.multicloud.entity;

import java.time.LocalDate;

public record Album(int id, String titolo, String descrizione, LocalDate dataCreazione,
                    int autoreId, String autoreUsername, long nElementi, double mediaPunteggio) {
    @Override
    public String toString() {
        return titolo;
    }
}
