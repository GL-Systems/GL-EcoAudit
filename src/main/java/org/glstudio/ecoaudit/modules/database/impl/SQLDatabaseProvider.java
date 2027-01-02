package org.glstudio.ecoaudit.modules.database.impl;

import com.zaxxer.hikari.HikariDataSource;
import org.glstudio.ecoaudit.modules.database.DatabaseManager;
import org.glstudio.ecoaudit.modules.database.DatabaseProvider;
import org.glstudio.nexus.storage.DataSources;
import org.glstudio.nexus.storage.DatabaseType;
import org.glstudio.nexus.utils.Diagnostics;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * An open SQL database, as the repository sees it: connections, single updates and the column type
 * of amounts on each backend. The pool itself is opened by {@link DatabaseManager}.
 */
public class SQLDatabaseProvider implements DatabaseProvider {

    private final HikariDataSource dataSource;
    private final DatabaseType type;

    /**
     * Wraps an open pool.
     *
     * @param dataSource the pool
     * @param type       its backend
     */
    public SQLDatabaseProvider(HikariDataSource dataSource, DatabaseType type) {
        this.dataSource = dataSource;
        this.type = type;
    }

    /**
     * Returns the column type of an amount.
     *
     * @return {@code DOUBLE PRECISION} on PostgreSQL, {@code DOUBLE} elsewhere
     */
    public String doubleType() {
        return type == DatabaseType.POSTGRESQL ? "DOUBLE PRECISION" : "DOUBLE";
    }

    /**
     * Returns the connection pool.
     *
     * @return the pool
     */
    public HikariDataSource dataSource() {
        return dataSource;
    }

    @Override
    public void shutdown() {
        if (dataSource.isClosed()) {
            return;
        }
        if (type != DatabaseType.H2) {
            dataSource.close();
            return;
        }
        try {
            DataSources.closeH2(dataSource);
        } catch (SQLException e) {
            Diagnostics.logFailure("SQLDatabaseProvider#shutdown", e);
            dataSource.close();
        }
    }

    @Override
    public boolean isInitialized() {
        return !dataSource.isClosed();
    }

    /**
     * Returns a connection of the pool.
     *
     * @return the connection; the caller closes it
     * @throws SQLException if the pool cannot give one
     */
    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    /**
     * Runs one update with its parameters.
     *
     * @param sql    the statement
     * @param params its parameters, in order
     * @throws SQLException if it fails
     */
    public void executeUpdate(String sql, Object... params) throws SQLException {
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                stmt.setObject(i + 1, params[i]);
            }
            stmt.executeUpdate();
        }
    }
}
