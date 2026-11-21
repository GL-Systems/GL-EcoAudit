package org.glstudio.ecoaudit.core;

import org.glstudio.ecoaudit.GEcoAudit;
import org.glstudio.nexus.lifecycle.Steps;
import org.glstudio.nexus.utils.LoggerUtils;

import java.time.Duration;

/**
 * Stops the plugin's services in reverse startup order; each step is isolated so one failure does
 * not skip the rest, and it is safe after a partial startup.
 */
public class ShutdownService {

    private static final Steps STEPS = Steps.of("ShutdownService");

    private final GEcoAudit plugin;

    /**
     * Creates the shutdown sequence.
     *
     * @param plugin the plugin being disabled
     */
    public ShutdownService(GEcoAudit plugin) {
        this.plugin = plugin;
    }

    /**
     * Runs every shutdown step. Pending writes are drained before the database closes.
     */
    public void stop() {
        STEPS.always("closeMenus", () -> {
            if (plugin.getMenuManager() != null) plugin.getMenuManager().closeAll();
            if (plugin.getChatInput() != null) plugin.getChatInput().shutdown();
        });
        STEPS.always("unregisterCommands", () -> {
            if (plugin.getCommandManager() != null) plugin.getCommandManager().unregisterAll();
        });
        STEPS.always("clearCache", () -> {
            if (plugin.getTransactionManager() != null) plugin.getTransactionManager().clearAll();
        });
        STEPS.always("drainExecutors", () -> {
            if (plugin.getExecutors() != null) plugin.getExecutors().shutdown(Duration.ofSeconds(10));
        });
        STEPS.always("closeDatabase", () -> {
            if (plugin.getDatabaseProvider() != null) {
                plugin.getDatabaseProvider().shutdown();
                LoggerUtils.logInfo("Database disconnected.");
            }
        });
    }
}
