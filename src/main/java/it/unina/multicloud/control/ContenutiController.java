package it.unina.multicloud.control;

import java.sql.SQLException;
import java.util.List;

import it.unina.multicloud.entity.Album;
import it.unina.multicloud.entity.ElementoMultimediale;
import it.unina.multicloud.entity.UtenteRef;

public class ContenutiController {

    public List<UtenteRef> elencoUtenti() throws SQLException {
        return Database.select("SELECT * FROM fn_elenco_utenti()",
                rs -> new UtenteRef(rs.getInt("id"), rs.getString("username")));
    }

    public List<ElementoMultimediale> elencoElementi(int utente, Integer autore, String tipoPlaylist)
            throws SQLException {
        return Database.select("SELECT * FROM fn_elenco_elementi(?, ?, ?)",
                rs -> new ElementoMultimediale(rs.getInt("id"), rs.getString("titolo"),
                        rs.getString("tipo"), rs.getInt("durata_sec"), rs.getString("descrizione"),
                        rs.getDate("data_creazione").toLocalDate(), rs.getInt("autore_id"),
                        rs.getString("autore_username"), rs.getString("album_titolo"),
                        rs.getDouble("media_punteggio"), rs.getLong("n_recensioni")),
                utente, autore, tipoPlaylist);
    }

    public int caricaElemento(int autore, String titolo, String tipo, int durataSec,
                              String descrizione, String copertina, Integer album) throws SQLException {
        return Database.selectInt("SELECT fn_carica_elemento(?, ?, ?, ?, ?, ?, ?)",
                autore, titolo, tipo, durataSec, descrizione, copertina, album);
    }

    public void assegnaAlbum(int utente, int elemento, Integer album) throws SQLException {
        Database.call("CALL sp_assegna_album(?, ?, ?)", utente, elemento, album);
    }

    public List<Album> elencoAlbum(Integer autore) throws SQLException {
        return Database.select("SELECT * FROM fn_elenco_album(?)",
                rs -> new Album(rs.getInt("id"), rs.getString("titolo"), rs.getString("descrizione"),
                        rs.getDate("data_creazione").toLocalDate(), rs.getInt("autore_id"),
                        rs.getString("autore_username"), rs.getLong("n_elementi"),
                        rs.getDouble("media_punteggio")),
                autore);
    }

    public int creaAlbum(int autore, String titolo, String descrizione, String copertina) throws SQLException {
        return Database.selectInt("SELECT fn_crea_album(?, ?, ?, ?)", autore, titolo, descrizione, copertina);
    }
}
