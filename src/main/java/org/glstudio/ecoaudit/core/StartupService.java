package org.glstudio.ecoaudit.core;

import org.bukkit.plugin.PluginManager;
import org.glstudio.ecoaudit.GEcoAudit;
import org.glstudio.ecoaudit.common.config.ConfigMigrations;
import org.glstudio.ecoaudit.core.util.Permissions;
import org.glstudio.ecoaudit.modules.command.TransactionsCommand;
import org.glstudio.ecoaudit.modules.command.ecoaudit.EcoAuditCommand;
import org.glstudio.ecoaudit.modules.database.DatabaseManager;
import org.glstudio.ecoaudit.modules.database.DatabaseProvider;
import org.glstudio.ecoaudit.modules.database.repository.TransactionRepository;
import org.glstudio.ecoaudit.modules.listener.TransactionsListener;
import org.glstudio.ecoaudit.modules.manager.TransactionManager;
import org.glstudio.ecoaudit.modules.service.AuditService;
import org.glstudio.ecoaudit.modules.service.TransactionService;
import org.glstudio.nexus.api.NexusAPI;
import org.glstudio.nexus.concurrent.NexusExecutors;
import org.glstudio.nexus.hooks.economy.VaultEconomy;
import org.glstudio.nexus.modules.command.CommandManager;
import org.glstudio.nexus.modules.lang.LanguageFile;
import org.glstudio.nexus.utils.ConfigFiles;
import org.glstudio.nexus.utils.Diagnostics;
import org.glstudio.nexus.utils.LoggerUtils;
import org.glstudio.nexus.utils.Tasks;
import org.glstudio.nexus.utils.TextFormat;

import java.util.function.BooleanSupplier;

/**
 * Starts the plugin's services in dependency order.
 */
public class StartupService {

    /** Expected {@code config-version} of every file. */
    private static final int CONFIG_VERSION = 2;

    private final GEcoAudit plugin;

    /**
     * Creates the startup sequence.
     *
     * @param plugin the plugin being enabled
     */
    public StartupService(GEcoAudit plugin) {
        this.plugin = plugin;
    }

    /**
     * Runs every startup step.
     *
     * @return {@code false} if a step failed and the plugin should disable itself
     */
    public boolean start() {
        boolean started = step("loadConfigs", this::loadConfigs)
                && step("loadExecutors", this::loadExecutors)
                && step("loadIntegrations", this::loadIntegrations)
                && step("loadDatabase", this::loadDatabase)
                && step("loadManagers", this::loadManagers)
                && step("registerCommands", this::registerCommands)
                && step("registerListeners", this::registerListeners)
                && step("startTasks", this::startTasks);
        if (!started) return false;

        LoggerUtils.sendEnable(plugin);
        return true;
    }

    private boolean step(String name, BooleanSupplier action) {
        try {
            return action.getAsBoolean();
        } catch (RuntimeException e) {
            Diagnostics.logFailure("StartupService#" + name, e);
            return false;
        }
    }

    private boolean loadConfigs() {
        ConfigManager configs = new ConfigManager(plugin);
        plugin.setConfigManager(configs);
        ConfigMigrations.apply(configs);
        ConfigFiles.checkVersions(configs.all(), CONFIG_VERSION);
        plugin.setMessages(new LanguageFile(configs.getLangConfig(), TextFormat.LEGACY).prefixPath(null));
        return true;
    }

    private boolean loadExecutors() {
        plugin.setExecutors(NexusExecutors.builder(plugin.getName()).ioThreads(4).ordered("storage").build());
        plugin.setTasks(new Tasks(plugin));
        return true;
    }

    private boolean loadIntegrations() {
        if (!VaultEconomy.get().isAvailable()) {
            LoggerUtils.logError(String.format("[%s] - Disabled due to no Vault dependency found!", plugin.getName()));
            return false;
        }
        return true;
    }

    private boolean loadDatabase() {
        try {
            LoggerUtils.logInfo("Initializing database connection...");
            DatabaseProvider provider = DatabaseManager.open(plugin.getConfigManager().getDatabaseConfig().resolved(),
                    plugin.getDataFolder());
            plugin.setDatabaseProvider(provider);
            TransactionRepository repository = TransactionRepository.create(provider, "transactions");
            repository.createTable();
            // After the table exists and before anything is read from it.
            DatabaseManager.copyIfRequested(plugin.getConfigManager().getDatabaseConfig().resolved(), provider,
                    plugin.getDataFolder());
            plugin.setTransactionRepository(repository);
            LoggerUtils.logSuccess("Database connected successfully.");
            return true;
        } catch (Exception e) {
            Diagnostics.logFailure("Database initialization", e);
            LoggerUtils.logError("Failed to initialize database! Disabling...");
            return false;
        }
    }

    private boolean loadManagers() {
        TransactionManager transactionManager = new TransactionManager();
        plugin.setTransactionManager(transactionManager);
        plugin.setMenuManager(NexusAPI.get().createMenuManager(plugin));
        plugin.setChatInput(NexusAPI.get().createChatInputManager(plugin));

        TransactionService transactionService = new TransactionService(plugin, plugin.getTransactionRepository(),
                transactionManager);
        plugin.setTransactionService(transactionService);
        plugin.setAuditService(new AuditService(plugin, transactionService));

        LoggerUtils.logSuccess("Services registered.");
        return true;
    }

    private boolean registerCommands() {
        CommandManager manager = NexusAPI.get().createCommandManager(plugin);
        plugin.setCommandManager(manager);
        plugin.getMessages().applyTo(manager, "global.no-permission", "global.only-players");
        boolean registered = manager.registerAll(
                new TransactionsCommand(manager, "transactions", Permissions.TRANSACTIONS, plugin),
                new EcoAuditCommand(manager, "ecoaudit", Permissions.ADMIN, plugin));
        if (registered) LoggerUtils.logSuccess("Commands registered.");
        return registered;
    }

    private boolean registerListeners() {
        PluginManager pm = plugin.getServer().getPluginManager();
        pm.registerEvents(new TransactionsListener(plugin, plugin.getAuditService()), plugin);
        LoggerUtils.logSuccess("Listeners registered.");
        return true;
    }

    private boolean startTasks() {
        int purgeAfterDays = plugin.getConfigManager().getMainConfig().getInt("transactions.purge-after-days", 0);
        if (purgeAfterDays <= 0) return true;

        // The cutoff is taken once at startup, so each run deletes what was already old then.
        long cutoff = System.currentTimeMillis() - (purgeAfterDays * 86400000L);

        plugin.getTasks().timerAsync(0L, 72000L, () ->
                plugin.getExecutors().ordered("storage").execute(() ->
                        plugin.getTransactionService().purgeOldRecords(cutoff)));

        plugin.getLogger().info("Auto-purge enabled: records older than " + purgeAfterDays + " days will be removed.");
        return true;
    }
}
