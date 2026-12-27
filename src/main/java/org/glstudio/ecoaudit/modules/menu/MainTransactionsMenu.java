package org.glstudio.ecoaudit.modules.menu;

import org.bukkit.entity.Player;
import org.glstudio.ecoaudit.GEcoAudit;
import org.glstudio.ecoaudit.modules.service.TransactionService;
import org.glstudio.nexus.concurrent.Futures;
import org.glstudio.nexus.hooks.economy.VaultEconomy;
import org.glstudio.nexus.modules.menu.Menu;
import org.glstudio.nexus.modules.menu.button.Button;
import org.glstudio.nexus.modules.menu.button.ButtonBuilder;
import org.glstudio.nexus.modules.menu.config.MenuConfig;
import org.glstudio.nexus.utils.CC;
import org.glstudio.nexus.utils.Diagnostics;
import org.glstudio.nexus.utils.KeyStyle;
import org.glstudio.nexus.utils.TextFormat;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The player's transactions menu: their head with their balance and totals, and the buttons that open
 * the payments they made and received. Layout and texts come from {@code menus/transactions-menu.yml};
 * the totals are loaded in the background.
 */
public class MainTransactionsMenu extends Menu {

    private final GEcoAudit plugin;
    private final Player player;
    private final MenuConfig config;

    private boolean statsLoaded;
    private int sentCount;
    private int receivedCount;
    private double sentTotal;
    private double receivedTotal;

    /**
     * Creates the menu and starts loading the totals.
     *
     * @param plugin the plugin
     * @param player the viewer
     */
    public MainTransactionsMenu(GEcoAudit plugin, Player player) {
        this(plugin, player, new MenuConfig(plugin.getConfigManager().getTransactionsMenu().of(player), KeyStyle.KEBAB,
                TextFormat.LEGACY));
    }

    private MainTransactionsMenu(GEcoAudit plugin, Player player, MenuConfig config) {
        super(plugin.getMenuManager(), player, CC.t(config.string("title", "&#c084fcTransactions")), config.size(27));
        this.plugin = plugin;
        this.player = player;
        this.config = config;
        setFiller(config.filler());
        loadStats();
    }

    private void loadStats() {
        TransactionService service = plugin.getTransactionService();
        Futures.log(CompletableFuture.runAsync(() -> {
            int sent = service.getSentCount(player.getUniqueId());
            int received = service.getReceivedCount(player.getUniqueId());
            double sentSum = service.getTotalSent(player.getUniqueId());
            double receivedSum = service.getTotalReceived(player.getUniqueId());
            plugin.getTasks().mainThread().execute(() -> {
                sentCount = sent;
                receivedCount = received;
                sentTotal = sentSum;
                receivedTotal = receivedSum;
                statsLoaded = true;
                if (!isDestroyed()) update();
            });
        }, plugin.getExecutors().io()), "MainTransactionsMenu#loadStats");
    }

    @Override
    protected void render() {
        clear();
        Map<Integer, Button> buttons = new HashMap<>();
        if (config.has("items.player-head")) buttons.put(config.slot("items.player-head", 13), head());
        config.put(buttons, "items.sent",
                () -> new TransactionListMenu(plugin, player, TransactionListMenu.Direction.SENT, null).openLater());
        config.put(buttons, "items.received",
                () -> new TransactionListMenu(plugin, player, TransactionListMenu.Direction.RECEIVED, null).openLater());
        config.putExtras(buttons, "extra");
        place(buttons);
    }

    private Button head() {
        DecimalFormat amounts = new DecimalFormat(plugin.getConfigManager().getMainConfig()
                .getString("formatting.economy-format", "#,##0.00"));
        ButtonBuilder builder = config.builder("items.player-head",
                "{player}", player.getName(), "{balance}", balance(amounts));
        builder.skullOwner(player);
        List<String> lore = new ArrayList<>(config.lore("items.player-head").stream()
                .map(line -> CC.t(line.replace("{player}", player.getName()).replace("{balance}", balance(amounts))))
                .toList());
        lore.add(MenuTexts.text(plugin, player, "menus.stats-separator"));
        if (statsLoaded) {
            lore.add(MenuTexts.text(plugin, player, "menus.stats-sent", "{count}", sentCount, "{total}", amounts.format(sentTotal)));
            lore.add(MenuTexts.text(plugin, player, "menus.stats-received", "{count}", receivedCount,
                    "{total}", amounts.format(receivedTotal)));
        } else {
            lore.add(MenuTexts.text(plugin, player, "menus.stats-loading"));
        }
        return builder.lore(lore).build();
    }

    private String balance(DecimalFormat amounts) {
        try {
            return amounts.format(VaultEconomy.get().balance(player));
        } catch (Exception e) {
            Diagnostics.logFailure("MainTransactionsMenu#balance", e);
            return amounts.format(0);
        }
    }
}
