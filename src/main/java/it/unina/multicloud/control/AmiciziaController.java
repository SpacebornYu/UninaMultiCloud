package it.unina.multicloud.control;

import java.sql.SQLException;
import java.util.List;

import it.unina.multicloud.entity.Amico;

public class AmiciziaController {

    public List<Amico> amici(int utente) throws SQLException {
        return Database.select("SELECT * FROM fn_amici(?)",
                rs -> new Amico(rs.getInt("id"), rs.getString("username"), rs.getString("nome"),
                        rs.getString("cognome"), rs.getDate("data_inizio").toLocalDate()),
                utente);
    }

    public void aggiungi(int utente, int altro) throws SQLException {
        Database.call("CALL sp_crea_amicizia(?, ?)", utente, altro);
    }

    public void rimuovi(int utente, int altro) throws SQLException {
        Database.call("CALL sp_rimuovi_amicizia(?, ?)", utente, altro);
    }
}
