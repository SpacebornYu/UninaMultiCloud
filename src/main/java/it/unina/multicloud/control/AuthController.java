package it.unina.multicloud.control;

import java.sql.SQLException;
import java.util.Optional;

import it.unina.multicloud.entity.Utente;

public class AuthController {

    public Optional<Utente> login(String username, String password) throws SQLException {
        return Database.select("SELECT * FROM fn_autentica(?, ?)",
                rs -> new Utente(rs.getInt("id"), rs.getString("username"),
                        rs.getString("nome"), rs.getString("cognome")),
                username, password).stream().findFirst();
    }
}
