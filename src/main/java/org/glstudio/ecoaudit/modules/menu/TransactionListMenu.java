package org.glstudio.ecoaudit.modules.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.glstudio.ecoaudit.GEcoAudit;
import org.glstudio.ecoaudit.modules.model.TransactionRecord;
import org.glstudio.nexus.modules.menu.Menu;
import org.glstudio.nexus.modules.menu.button.Button;
import org.glstudio.nexus.modules.menu.button.ButtonBuilder;
import org.glstudio.nexus.modules.menu.config.MenuConfig;
import org.glstudio.nexus.modules.menu.config.MenuSupport;
import org.glstudio.nexus.modules.menu.placeholder.Placeholders;
import org.glstudio.nexus.utils.CC;
import org.glstudio.nexus.utils.ConfigFile;
import org.glstudio.nexus.utils.DateFormats;
import org.glstudio.nexus.utils.KeyStyle;
import org.glstudio.nexus.utils.LoggerUtils;
import org.glstudio.nexus.utils.TextFormat;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Paged list of the payments a player made or received, newest first, or of a name search. Each page
 * is loaded in the background when it is opened. Layout and texts come from
 * {@code menus/transactions-sent.yml} and {@code menus/transactions-received.yml}.
 */
public class TransactionListMenu extends Menu {

    /** Which payments the list shows. */
    public enum Direction {
        /** The payments the player made. */
        SENT,
        /** The payments the player received. */
        RECEIVED
    }

    private final GEcoAudit plugin;
    private final Player player;
    private final Direction direction;
    private final @Nullable String searchQuery;
    private final MenuConfig config;
    private final List<Integer> contentSlots;
    private final int perPage;

    private List<TransactionRecord> currentPageData;
    private boolean loading = true;
    private int page;

    /**
     * Opens the first page.
     *
     * @param plugin      the plugin
     * @param player      the viewer
     * @param direction   which payments to list
     * @param searchQuery a name to search for instead, or {@code null}
     */
    public TransactionListMenu(GEcoAudit plugin, Player player, Direction direction, @Nullable String searchQuery) {
        this(plugin, player, direction, searchQuery, config(plugin, player, direction));
    }

    private TransactionListMenu(GEcoAudit plugin, Player player, Direction direction, @Nullable String searchQuery,
                                MenuConfig config) {
        super(plugin.getMenuManager(), player, CC.t(config.string("title",
                direction == Direction.SENT ? "&#ff6b6bSent Transactions" : "&#51cf66Received Transactions")),
                config.size(54));
        this.plugin = plugin;
        this.player = player;
        this.direction = direction;
        this.searchQuery = searchQuery == null || searchQuery.isEmpty() ? null : searchQuery;
        this.config = config;
        this.contentSlots = MenuSupport.contentSlots(config, getSize());
        int maxEntries = plugin.getConfigManager().getMainConfig().getInt("transactions.max-entries-per-page", 45);
        this.perPage = Math.max(1, Math.min(maxEntries, contentSlots.size()));
        setFiller(config.filler());
        loadPage(0);
    }

    private static MenuConfig config(GEcoAudit plugin, Player viewer, Direction direction) {
        ConfigFile file = (direction == Direction.SENT
                ? plugin.getConfigManager().getNegativeTransactionsMenu()
                : plugin.getConfigManager().getPositiveTransactionsMenu()).of(viewer);
        return new MenuConfig(file, KeyStyle.KEBAB, TextFormat.LEGACY);
    }

    @Override
    protected void render() {
        clear();
        Map<Integer, Button> buttons = new HashMap<>();
        if (loading || currentPageData == null) {
            int slot = config.slot("items.empty", 4);
            buttons.put(slot, ButtonBuilder.of(Material.HOPPER).name(MenuTexts.text(plugin, player, "menus.loading")).build());
        } else if (currentPageData.isEmpty()) {
            if (config.has("items.empty")) buttons.put(config.slot("items.empty", 4), config.builder("items.empty").build());
        } else {
            DecimalFormat amounts = new DecimalFormat(plugin.getConfigManager().getMainConfig()
                    .getString("formatting.economy-format", "#,##0.00"));
            DateTimeFormatter dates = DateFormats.of(plugin.getConfigManager().getMainConfig()
                            .getString("formatting.date-format", "dd/MM/yyyy hh:mm:ss a"), "dd/MM/yyyy hh:mm:ss a",
                    ZoneId.systemDefault(), LoggerUtils::logWarn);
            for (int i = 0; i < currentPageData.size() && i < contentSlots.size(); i++) {
                buttons.put(contentSlots.get(i), entry(currentPageData.get(i), amounts, dates));
            }
        }

        if (config.has("items.search")) buttons.put(config.slot("items.search", 0), searchButton());
        config.put(buttons, "items.back", () -> new MainTransactionsMenu(plugin, player).openLater());
        if (page > 0) {
            config.put(buttons, "items.previous-page", () -> loadPage(page - 1));
        }
        if (currentPageData != null && currentPageData.size() >= perPage) {
            config.put(buttons, "items.next-page", () -> loadPage(page + 1));
        }
        config.put(buttons, "items.close", player::closeInventory);
        config.putExtras(buttons, "extra");
        place(buttons);
    }

    @Override
    protected Collection<Integer> fillerSkips() {
        return contentSlots;
    }

    private void loadPage(int newPage) {
        page = Math.max(0, newPage);
        loading = true;
        int offset = page * perPage;
        var service = plugin.getTransactionService();
        Consumer<List<TransactionRecord>> show = records -> {
            currentPageData = records;
            loading = false;
            if (!isDestroyed()) update();
        };
        if (searchQuery != null) {
            service.searchTransactionsAsync(searchQuery, offset, perPage, show);
        } else if (direction == Direction.SENT) {
            service.getSentTransactionsAsync(player.getUniqueId(), offset, perPage, show);
        } else {
            service.getReceivedTransactionsAsync(player.getUniqueId(), offset, perPage, show);
        }
    }

    private Button searchButton() {
        ButtonBuilder builder = config.builder("items.search");
        if (searchQuery != null) {
            builder.lore(List.of(MenuTexts.text(plugin, player, "menus.searching", "{query}", searchQuery),
                    MenuTexts.text(plugin, player, "menus.clear-search")));
        }
        return builder.onClickSimple(() -> {
            if (searchQuery != null) {
                new TransactionListMenu(plugin, player, direction, null).openLater();
                return;
            }
            player.closeInventory();
            plugin.getChatInput().request(player)
                    .onInput(input -> new TransactionListMenu(plugin, player, direction, input).open())
                    .start();
            player.sendMessage(MenuTexts.text(plugin, player, "menus.search-prompt"));
        }).build();
    }

    private Button entry(TransactionRecord record, DecimalFormat amounts, DateTimeFormatter dates) {
        boolean sent = direction == Direction.SENT;
        UUID otherId = sent ? record.recipientUUID() : record.senderUUID();
        String other = sent ? record.recipientName() : record.senderName();
        Object[] pairs = {"{target}", other == null ? "" : other, "{amount}", amounts.format(record.amount()),
                "{date}", DateFormats.format(dates, record.timestamp())};
        ButtonBuilder builder = config.builder("items.entry", pairs);
        if (otherId != null) builder.skullOwner(plugin.getServer().getOfflinePlayer(otherId));
        String category = record.category();
        if (category != null && !category.isEmpty()) {
            List<String> lore = new ArrayList<>(Placeholders.apply(config.lore("items.entry"), pairs).stream()
                    .map(CC::t).toList());
            lore.add(MenuTexts.text(plugin, player, "menus.category", "{category}", category));
            builder.lore(lore);
        }
        return builder.build();
    }
}
