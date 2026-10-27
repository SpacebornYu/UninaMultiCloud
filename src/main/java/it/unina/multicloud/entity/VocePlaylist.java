package it.unina.multicloud.entity;

public record VocePlaylist(int elementoId, int posizione, String titolo, String tipo,
                           int durataSec, String autoreUsername) {
    public String durataFormattata() {
        return String.format("%d:%02d", durataSec / 60, durataSec % 60);
    }
}
