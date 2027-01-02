package org.glstudio.ecoaudit.modules.database;

import org.glstudio.ecoaudit.modules.database.impl.MongoDBProvider;
import org.glstudio.ecoaudit.modules.database.impl.SQLDatabaseProvider;
import org.glstudio.nexus.storage.DatabaseSettings;
import org.glstudio.nexus.storage.DatabaseTransfer;
import org.glstudio.nexus.storage.DatabaseType;
import org.glstudio.nexus.storage.JdbcTuning;
import org.glstudio.nexus.storage.StorageDefaults;
import org.glstudio.nexus.utils.LoggerUtils;
import org.glstudio.nexus.utils.ResolvedConfig;

import java.io.File;
import java.util.Map;

/**
 * Opens the database of {@code database.yml} with Nexus' {@link DatabaseSettings}, connecting exactly as
 * GL-EcoAudit always did.
 */
public final class DatabaseManager {

    /** GL-EcoAudit's names: the GL-EcoAudit database, and GL-EcoAudit.db or GL-EcoAudit in the plugin's folder. */
    private static final StorageDefaults DEFAULTS = new StorageDefaults("GL-EcoAudit", "GL-EcoAudit", "GL-EcoAudit", "")
            .withFileFolder("");
    /** The URL settings GL-EcoAudit used before moving to Nexus. */
    private static final JdbcTuning TUNING = JdbcTuning.none()
            .url(DatabaseType.MYSQL, "serverTimezone=UTC")
            .url(DatabaseType.MARIADB, "serverTimezone=UTC")
            .url(DatabaseType.H2, "MODE=MySQL;DB_CLOSE_DELAY=-1")
            .properties(DatabaseType.SQLITE, Map.of("journal_mode", "WAL", "foreign_keys", "true"));

    private DatabaseManager() {
    }

    /**
     * Connects to the configured backend. Blocks the calling thread, so it only runs while the plugin
     * starts.
     *
     * @param config     {@code database.yml}
     * @param dataFolder the plugin's folder
     * @return the open database
     * @throws IllegalStateException with a hint about what to check
     */
    public static DatabaseProvider open(ResolvedConfig config, File dataFolder) {
        DatabaseSettings settings = DatabaseSettings.read(config, DEFAULTS);
        LoggerUtils.logInfo("Selected database type: " + settings.type().id());
        try {
            if (settings.isMongo()) return new MongoDBProvider(settings.connectMongo());
            return new SQLDatabaseProvider(settings.openPool(dataFolder, TUNING), settings.type());
        } catch (Exception e) {
            throw settings.failure(e);
        }
    }

    /**
     * Copies the database named by {@code copy-from} in {@code database.yml} into the one just opened, once its
     * tables exist and before anything is read from them. Mongo is never copied.
     *
     * @param config     {@code database.yml}
     * @param provider   the open database
     * @param dataFolder the plugin's folder
     * @throws IllegalStateException when a copy was asked for and could not be made
     */
    public static void copyIfRequested(ResolvedConfig config, DatabaseProvider provider, File dataFolder) {
        if (provider instanceof SQLDatabaseProvider sql) {
            DatabaseTransfer.copyIfRequested(DatabaseSettings.read(config, DEFAULTS), sql.dataSource(), dataFolder);
        }
    }
}
