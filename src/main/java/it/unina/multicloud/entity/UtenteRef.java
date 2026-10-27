package it.unina.multicloud.entity;

// Riferimento sintetico a un utente per filtri e selettori
public record UtenteRef(int id, String username) {
    @Override
    public String toString() {
        return username;
    }
}
