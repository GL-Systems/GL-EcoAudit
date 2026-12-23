package org.glstudio.ecoaudit.core;

import lombok.Getter;
import org.glstudio.ecoaudit.GEcoAudit;
import org.glstudio.nexus.utils.ConfigFile;
import org.glstudio.nexus.utils.LoggerUtils;

import java.util.List;
import java.util.Locale;

/**
 * Owns the plugin's YAML files: configuration, language, database and the three menus.
 */
@Getter
public class ConfigManager {

    private final ConfigFile mainConfig, langConfig, databaseConfig;
    private final ConfigFile transactionsMenu, negativeTransactionsMenu, positiveTransactionsMenu;

    /**
     * Loads every file, copying it from the jar first if missing.
     *
     * @param plugin the plugin
     */
    public ConfigManager(GEcoAudit plugin) {
        this.mainConfig = new ConfigFile(plugin, "config.yml");
        this.langConfig = new ConfigFile(plugin, "language.yml");
        this.databaseConfig = new ConfigFile(plugin, "database.yml");
        this.transactionsMenu = new ConfigFile(plugin, "menus", "transactions-menu.yml");
        this.negativeTransactionsMenu = new ConfigFile(plugin, "menus", "transactions-sent.yml");
        this.positiveTransactionsMenu = new ConfigFile(plugin, "menus", "transactions-received.yml");
        all().forEach(ConfigManager::reportLegacyKeys);
    }

    /**
     * Returns every file.
     *
     * @return the files
     */
    public List<ConfigFile> all() {
        return List.of(mainConfig, langConfig, databaseConfig, transactionsMenu, negativeTransactionsMenu,
                positiveTransactionsMenu);
    }

    /**
     * Re-reads every file from disk.
     */
    public void reloadConfigs() {
        mainConfig.reload();
        langConfig.reload();
        databaseConfig.reload();
        transactionsMenu.reload();
        negativeTransactionsMenu.reload();
        positiveTransactionsMenu.reload();
        all().forEach(ConfigManager::reportLegacyKeys);
    }

    /**
     * Logs an error when a file is still written with the old UPPER_SNAKE or snake_case keys. Those
     * keys are no longer read, so the file's values are ignored until its keys are rewritten in
     * kebab-case.
     *
     * @param file         the file
     * @param dataSections sections whose keys are ids chosen by the user, which are not checked
     */
    public static void reportLegacyKeys(ConfigFile file, String... dataSections) {
        for (String path : file.getKeys(true)) {
            String key = path.substring(path.lastIndexOf('.') + 1);
            boolean data = false;
            for (String section : dataSections) {
                if (path.startsWith(section + ".") && path.indexOf('.', section.length() + 1) < 0) data = true;
            }
            if (data || (key.equals(key.toLowerCase(Locale.ROOT)) && !key.contains("_"))) continue;
            LoggerUtils.logError(file.getFileName() + " uses old keys such as '" + path
                    + "', which GL-EcoAudit no longer reads; its values are ignored. Rewrite its keys in kebab-case "
                    + "(" + path.toLowerCase(Locale.ROOT).replace('_', '-') + ") or delete it to get "
                    + "the new default.");
            return;
        }
    }
}
