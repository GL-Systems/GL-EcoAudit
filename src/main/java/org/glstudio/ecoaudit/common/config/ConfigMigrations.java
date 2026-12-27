package org.glstudio.ecoaudit.common.config;

import org.bukkit.configuration.ConfigurationSection;
import org.glstudio.ecoaudit.core.ConfigManager;
import org.glstudio.nexus.modules.menu.config.MenuMigrations;
import org.glstudio.nexus.storage.DatabaseMigrations;
import org.glstudio.nexus.utils.ConfigFile;
import org.glstudio.nexus.utils.ConfigMigrator;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Upgrades the server's files when their layout changes, keeping every value the server set.
 */
public final class ConfigMigrations {

    private ConfigMigrations() {
    }

    /**
     * Runs the pending steps of every file. Called before the version check.
     *
     * @param configs the plugin's files
     */
    public static void apply(ConfigManager configs) {
        // 2: database.yml in the layout every GL plugin reads with Nexus. It connects as before: MySQL
        // without SSL, pools of 25 and Mongo users authenticated against the plugin's database.
        ConfigMigrator.of(configs.getDatabaseConfig()).step(2, file -> {
            if (file.isSet("settings.mongo.database") && !file.isSet("settings.mongo.auth.database")) {
                file.set("settings.mongo.auth.database", file.getString("settings.mongo.database"));
            }
            if (!DatabaseMigrations.fromSettingsLayout(file)) return;
            if (!file.isSet("mysql.use-ssl")) file.set("mysql.use-ssl", false);
            if (!file.isSet("mysql.pool-size")) file.set("mysql.pool-size", 25);
            if (!file.isSet("postgresql.pool-size")) file.set("postgresql.pool-size", 25);
        }).migrate(2);

        // 2: the menus in the common layout: buttons under items, a filler section and an entry item.
        // Every language's copy of each menu.
        for (ConfigFile menu : configs.getTransactionsMenu().files()) {
            ConfigMigrator.of(menu).step(2, file -> {
                MenuMigrations.moveToItems(file, "", Set.of("player-head", "sent", "received"));
                if (!file.isSet("items.player-head.material")) file.set("items.player-head.material", "PLAYER_HEAD");
                ConfigurationSection border = file.getConfigurationSection("border");
                if (border != null && border.getBoolean("enabled", false) && !file.isSet("filler")) {
                    border.set("enabled", null);
                    file.createSection("filler", border.getValues(true));
                }
                file.set("border", null);
                MenuMigrations.keepWithoutFiller(file);
            }).migrate(2);
        }
        List<ConfigFile> lists = new ArrayList<>(configs.getNegativeTransactionsMenu().files());
        lists.addAll(configs.getPositiveTransactionsMenu().files());
        for (ConfigFile menu : lists) {
            ConfigMigrator.of(menu).step(2, file -> {
                MenuMigrations.moveToItems(file, "", Set.of("search", "back", "previous-page", "next-page", "close"));
                if (file.isSet("items.search") && !file.isSet("items.search.slot")) file.set("items.search.slot", 0);
                ConfigMigrator.move(file, "entry-name", "items.entry.name");
                ConfigMigrator.move(file, "entry-lore", "items.entry.lore");
                if (file.isSet("items.entry") && !file.isSet("items.entry.material")) {
                    file.set("items.entry.material", "PLAYER_HEAD");
                }
                if (ConfigMigrator.move(file, "no-transactions", "items.empty.name")) {
                    file.set("items.empty.slot", 4);
                    file.set("items.empty.material", "BARRIER");
                }
                MenuMigrations.keepWithoutFiller(file);
            }).migrate(2);
        }
    }
}
