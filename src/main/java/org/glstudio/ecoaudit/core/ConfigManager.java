package org.glstudio.ecoaudit.core;

import lombok.Getter;
import org.glstudio.ecoaudit.GEcoAudit;
import org.glstudio.nexus.modules.lang.Languages;
import org.glstudio.nexus.modules.lang.LocalizedFile;
import org.glstudio.nexus.utils.ConfigFile;
import org.glstudio.nexus.utils.ConfigSet;
import org.glstudio.nexus.utils.LoggerUtils;

import java.util.Locale;

/**
 * Owns the plugin's YAML files: configuration, language, database and the three menus.
 *
 * <p>The messages ({@code lang/lang_<code>.yml}) and the menus have one copy per language: {@code lang} in
 * {@code config.yml} picks one for everybody, or {@code player} lets each player read their own. The menus sit
 * in {@code menus/} with one language and in {@code menus/<code>/} with {@code lang: player}.
 */
@Getter
public class ConfigManager extends ConfigSet {

    private final ConfigFile mainConfig, databaseConfig;
    private final Languages languages;
    private final LocalizedFile langConfig;
    private final LocalizedFile transactionsMenu, negativeTransactionsMenu, positiveTransactionsMenu;

    /**
     * Loads every file, copying it from the jar first if missing.
     *
     * @param plugin the plugin
     */
    public ConfigManager(GEcoAudit plugin) {
        this.mainConfig = track(new ConfigFile(plugin, "config.yml"));
        this.languages = track(Languages.of(plugin, mainConfig));
        this.langConfig = track(LocalizedFile.messages(plugin, languages));
        this.databaseConfig = track(new ConfigFile(plugin, "database.yml"));
        this.transactionsMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "transactions-menu.yml"));
        this.negativeTransactionsMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "transactions-sent.yml"));
        this.positiveTransactionsMenu = track(LocalizedFile.inFolder(plugin, languages, "menus",
                "transactions-received.yml"));
        all().forEach(ConfigManager::reportLegacyKeys);
    }

    /**
     * Re-reads every file from disk.
     */
    public void reloadConfigs() {
        reload();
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
