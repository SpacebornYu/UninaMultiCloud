package it.unina.multicloud.control;

import java.sql.SQLException;

import it.unina.multicloud.entity.Report;

public class ReportController {

    public Report report(int utente) throws SQLException {
        return Database.select("SELECT * FROM fn_report_utente(?)",
                rs -> new Report(rs.getLong("n_brani"), rs.getLong("n_album"),
                        rs.getLong("n_playlist"), rs.getDouble("media_recensioni")),
                utente).get(0);
    }
}
