package com.splitease.dao;

import com.splitease.exception.ApiException;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Opens JDBC connections to MySQL. Credentials live in db.properties
 * (src/main/resources), never inside the Java code. The environment variables
 * SPLITEASE_DB_URL, SPLITEASE_DB_USER and SPLITEASE_DB_PASSWORD override them.
 */
public final class DBUtil {

    private static final Logger LOG = Logger.getLogger(DBUtil.class.getName());
    private static final Properties CONFIG = new Properties();

    static {
        try (InputStream in = DBUtil.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in == null) {
                throw new IllegalStateException("db.properties not found on the classpath");
            }
            CONFIG.load(in);
            // Explicit load: needed when the driver jar sits inside the WAR on GlassFish
            Class.forName(CONFIG.getProperty("db.driver"));
        } catch (IOException | ClassNotFoundException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private DBUtil() { }

    public static Connection getConnection() {
        try {
            return DriverManager.getConnection(
                    setting("SPLITEASE_DB_URL", "db.url"),
                    setting("SPLITEASE_DB_USER", "db.user"),
                    setting("SPLITEASE_DB_PASSWORD", "db.password"));
        } catch (SQLException e) {
            throw ApiException.serverError("Cannot connect to the database. Is MySQL running?", e);
        }
    }

    /** An environment variable, when set, wins over db.properties. */
    private static String setting(String envName, String key) {
        String env = System.getenv(envName);
        return env == null || env.isBlank() ? CONFIG.getProperty(key) : env;
    }

    /** Wraps a checked SQLException into the API's unchecked exception. The SQL detail
     * goes to the server log only: it must not reach the browser. */
    public static ApiException wrap(SQLException e) {
        if ("23000".equals(e.getSQLState())) {      // integrity constraint (duplicate e-mail etc.)
            LOG.log(Level.WARNING, "Integrity constraint", e);
            return ApiException.conflict("This record already exists or refers to something that does not");
        }
        return ApiException.serverError("The database could not complete this request", e);
    }
}
