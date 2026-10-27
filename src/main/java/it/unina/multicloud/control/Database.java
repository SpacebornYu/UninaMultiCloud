package it.unina.multicloud.control;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import org.postgresql.util.PSQLException;

// Helper JDBC per PostgreSQL. Configurabile tramite DB_URL, DB_USER e DB_PASSWORD.
public final class Database {

    private static final String DEFAULT_URL_5432 =
            "jdbc:postgresql://localhost:5432/unimulticloud?currentSchema=unimulticloud";
    private static final String DEFAULT_URL_5431 =
            "jdbc:postgresql://localhost:5431/unimulticloud?currentSchema=unimulticloud";
    private static final String USER = env("DB_USER", "postgres");
    private static final String PASSWORD = env("DB_PASSWORD", "postgres");

    private static String activeUrl = null;

    private Database() {
    }

    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private static String env(String name, String def) {
        String v = System.getenv(name);
        return v == null || v.isBlank() ? def : v;
    }

    private static Connection connect() throws SQLException {
        String envUrl = System.getenv("DB_URL");
        if (envUrl != null && !envUrl.isBlank()) {
            return DriverManager.getConnection(envUrl, USER, PASSWORD);
        }
        if (activeUrl != null) {
            return DriverManager.getConnection(activeUrl, USER, PASSWORD);
        }
        // Se non specificato, prova prima la porta standard 5432; se fallisce, prova la 5431 (Postgres.app)
        try {
            Connection c = DriverManager.getConnection(DEFAULT_URL_5432, USER, PASSWORD);
            activeUrl = DEFAULT_URL_5432;
            return c;
        } catch (SQLException e1) {
            try {
                Connection c = DriverManager.getConnection(DEFAULT_URL_5431, USER, PASSWORD);
                activeUrl = DEFAULT_URL_5431;
                return c;
            } catch (SQLException e2) {
                throw e1; // rilancia l'errore originario sulla porta di default
            }
        }
    }

    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            if (params[i] == null) {
                ps.setNull(i + 1, Types.NULL);
            } else {
                ps.setObject(i + 1, params[i]);
            }
        }
    }

    public static <T> List<T> select(String sql, RowMapper<T> mapper, Object... params) throws SQLException {
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(mapper.map(rs));
                }
                return out;
            }
        }
    }

    public static void call(String sql, Object... params) throws SQLException {
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            ps.execute();
        }
    }

    public static int selectInt(String sql, Object... params) throws SQLException {
        List<Integer> r = select(sql, rs -> rs.getInt(1), params);
        return r.get(0);
    }

    // Estrae il messaggio del RAISE EXCEPTION dai trigger/procedure di PostgreSQL
    public static String messaggio(Exception e) {
        if (e instanceof PSQLException p && p.getServerErrorMessage() != null
                && p.getServerErrorMessage().getMessage() != null) {
            return p.getServerErrorMessage().getMessage();
        }
        return e.getMessage();
    }
}
