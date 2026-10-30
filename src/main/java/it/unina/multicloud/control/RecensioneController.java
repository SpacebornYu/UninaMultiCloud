package it.unina.multicloud.control;

import java.sql.SQLException;
import java.util.List;

import it.unina.multicloud.entity.Recensione;

public class RecensioneController {

    private List<Recensione> elenco(String sql, int id) throws SQLException {
        return Database.select(sql,
                rs -> new Recensione(rs.getString("autore_username"), rs.getInt("punteggio"),
                        rs.getString("testo"), rs.getTimestamp("data_recensione").toLocalDateTime()),
                id);
    }

    public List<Recensione> recensioniElemento(int elemento) throws SQLException {
        return elenco("SELECT * FROM fn_recensioni_elemento(?)", elemento);
    }

    public List<Recensione> recensioniAlbum(int album) throws SQLException {
        return elenco("SELECT * FROM fn_recensioni_album(?)", album);
    }

    public List<Recensione> recensioniPlaylist(int playlist) throws SQLException {
        return elenco("SELECT * FROM fn_recensioni_playlist(?)", playlist);
    }

    public void recensisciElemento(int utente, int elemento, int punteggio, String testo) throws SQLException {
        Database.call("CALL sp_recensisci_elemento(?, ?, ?, ?)", utente, elemento, punteggio, testo);
    }

    public void recensisciAlbum(int utente, int album, int punteggio, String testo) throws SQLException {
        Database.call("CALL sp_recensisci_album(?, ?, ?, ?)", utente, album, punteggio, testo);
    }

    public void recensisciPlaylist(int utente, int playlist, int punteggio, String testo) throws SQLException {
        Database.call("CALL sp_recensisci_playlist(?, ?, ?, ?)", utente, playlist, punteggio, testo);
    }
}
