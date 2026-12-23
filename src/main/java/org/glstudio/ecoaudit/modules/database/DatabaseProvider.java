package org.glstudio.ecoaudit.modules.database;

/**
 * An open database: SQL or MongoDB, opened by {@link DatabaseManager}.
 */
public interface DatabaseProvider {

    /**
     * Closes the connection.
     */
    void shutdown();

    /**
     * Returns whether the connection is open.
     *
     * @return {@code true} until {@link #shutdown()}
     */
    boolean isInitialized();
}
