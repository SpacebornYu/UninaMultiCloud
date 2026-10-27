package it.unina.multicloud.entity;

import java.time.LocalDateTime;

public record Recensione(String autoreUsername, int punteggio, String testo, LocalDateTime data) {
}
