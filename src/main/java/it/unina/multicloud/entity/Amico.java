package it.unina.multicloud.entity;

import java.time.LocalDate;

public record Amico(int id, String username, String nome, String cognome, LocalDate dataInizio) {
}
