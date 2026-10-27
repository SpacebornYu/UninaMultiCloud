package it.unina.multicloud.entity;

public record Utente(int id, String username, String nome, String cognome) {
    @Override
    public String toString() {
        return username;
    }
}
