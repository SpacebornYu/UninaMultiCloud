package it.unina.multicloud.control;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

import it.unina.multicloud.entity.ModificaPlaylist;
import it.unina.multicloud.entity.Playlist;
import it.unina.multicloud.entity.PlaylistVisibile;
import it.unina.multicloud.entity.VocePlaylist;

public class PlaylistController {

    private static Playlist mapPlaylist(java.sql.ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("ultima_modifica_data");
        return new Playlist(rs.getInt("id"), rs.getString("nome"), rs.getString("tipo"),
                rs.getDate("data_creazione").toLocalDate(), rs.getLong("n_elementi"),
                rs.getString("ultima_modifica_utente"),
                ts == null ? null : ts.toLocalDateTime());
    }

    public List<Playlist> proprie(int utente) throws SQLException {
        return Database.select("SELECT * FROM fn_playlist_proprie(?)",
                PlaylistController::mapPlaylist, utente);
    }

    public List<Playlist> modificabili(int utente) throws SQLException {
        return Database.select("SELECT * FROM fn_playlist_modificabili(?)",
                PlaylistController::mapPlaylist, utente);
    }

    public List<PlaylistVisibile> visibili(int utente) throws SQLException {
        return Database.select("SELECT * FROM fn_playlist_visibili(?)",
                rs -> {
                    Timestamp ts = rs.getTimestamp("ultima_modifica_data");
                    return new PlaylistVisibile(rs.getInt("id"), rs.getString("nome"), rs.getString("tipo"),
                            rs.getString("proprietario_username"), rs.getLong("n_elementi"),
                            rs.getDouble("media_punteggio"), rs.getBoolean("collaborativa"),
                            rs.getString("ultima_modifica_utente"),
                            ts == null ? null : ts.toLocalDateTime());
                },
                utente);
    }

    public List<VocePlaylist> contenuto(int playlist) throws SQLException {
        return Database.select("SELECT * FROM fn_contenuto_playlist(?)",
                rs -> new VocePlaylist(rs.getInt("elemento_id"), rs.getInt("posizione"),
                        rs.getString("titolo"), rs.getString("tipo"), rs.getInt("durata_sec"),
                        rs.getString("autore_username")),
                playlist);
    }

    public List<ModificaPlaylist> storicoModifiche(int playlist) throws SQLException {
        return Database.select("SELECT * FROM fn_modifiche_playlist(?)",
                rs -> new ModificaPlaylist(rs.getString("utente_username"), rs.getString("azione"),
                        rs.getTimestamp("data_modifica").toLocalDateTime()),
                playlist);
    }

    public int crea(int utente, String nome, String tipo) throws SQLException {
        return Database.selectInt("SELECT fn_crea_playlist(?, ?, ?)", utente, nome, tipo);
    }

    public void modifica(int utente, int playlist, String nome, String tipo) throws SQLException {
        Database.call("CALL sp_modifica_playlist(?, ?, ?, ?)", utente, playlist, nome, tipo);
    }

    public void elimina(int utente, int playlist) throws SQLException {
        Database.call("CALL sp_elimina_playlist(?, ?)", utente, playlist);
    }

    public void aggiungiElemento(int utente, int playlist, int elemento) throws SQLException {
        Database.call("CALL sp_aggiungi_a_playlist(?, ?, ?)", utente, playlist, elemento);
    }

    public void rimuoviElemento(int utente, int playlist, int elemento) throws SQLException {
        Database.call("CALL sp_rimuovi_da_playlist(?, ?, ?)", utente, playlist, elemento);
    }

    public void spostaElemento(int utente, int playlist, int elemento, int nuovaPosizione) throws SQLException {
        Database.call("CALL sp_sposta_in_playlist(?, ?, ?, ?)", utente, playlist, elemento, nuovaPosizione);
    }

    public void condividi(int utente, int playlist, int destinatario) throws SQLException {
        Database.call("CALL sp_condividi_playlist(?, ?, ?)", utente, playlist, destinatario);
    }
}
