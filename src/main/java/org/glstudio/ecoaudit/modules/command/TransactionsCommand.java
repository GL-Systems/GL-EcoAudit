package org.glstudio.ecoaudit.modules.command;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.glstudio.ecoaudit.GEcoAudit;
import org.glstudio.ecoaudit.core.util.Permissions;
import org.glstudio.ecoaudit.modules.menu.MainTransactionsMenu;
import org.glstudio.ecoaudit.modules.menu.TransactionListMenu;
import org.glstudio.ecoaudit.modules.model.TransactionRecord;
import org.glstudio.ecoaudit.modules.service.TransactionService;
import org.glstudio.nexus.modules.command.Command;
import org.glstudio.nexus.modules.command.CommandManager;
import org.glstudio.nexus.modules.lang.LanguageFile;
import org.glstudio.nexus.utils.Players;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code /transactions [top [sent|received] | search <name> | <player>]}: the player's payment
 * history, the rankings, a name search, or another player's history.
 *
 * <p>Not a {@code CommandGroup}: the first argument is either a subcommand or a player name, and
 * administrators get player names in its completion.
 */
public class TransactionsCommand extends Command {

    private final GEcoAudit plugin;

    /**
     * Creates the command.
     *
     * @param manager    the command manager
     * @param name       the command label
     * @param permission the permission needed to use the command at all
     * @param plugin     the plugin
     */
    public TransactionsCommand(CommandManager manager, String name, String permission, GEcoAudit plugin) {
        super(manager, name, permission);
        this.plugin = plugin;
    }

    @Override
    public List<String> aliases() {
        return List.of("trans", "tx");
    }

    @Override
    public List<String> usage() {
        return plugin.getMessages().rawList("commands.transactions.usage");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length == 0) {
            openOwn(sender);
            return;
        }

        switch (args[0].toLowerCase()) {
            case "top" -> handleTop(sender, args);
            case "search" -> handleSearch(sender, args);
            default -> handleInspect(sender, args[0]);
        }
    }

    private void openOwn(CommandSender sender) {
        LanguageFile messages = plugin.getMessages();
        if (!(sender instanceof Player player)) {
            messages.send(sender, "global.only-players");
            return;
        }
        if (!player.hasPermission(getPermission())) {
            messages.send(sender, "global.no-permission");
            return;
        }
        new MainTransactionsMenu(plugin, player).open();
    }

    private void handleInspect(CommandSender sender, String targetName) {
        LanguageFile messages = plugin.getMessages();
        if (!sender.hasPermission(Permissions.ADMIN)) {
            messages.send(sender, "global.no-permission");
            return;
        }

        if (!(sender instanceof Player)) {
            messages.send(sender, "global.only-players");
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(targetName);
        if (target == null) target = Players.online(targetName).orElse(null);
        if (target == null) {
            messages.send(sender, "commands.transactions.player-not-found", "{player}", targetName);
            return;
        }

        // The menu is built for, and opened to, the inspected player.
        new MainTransactionsMenu(plugin, (Player) target).open();
    }

    private void handleSearch(CommandSender sender, String[] args) {
        LanguageFile messages = plugin.getMessages();
        if (!(sender instanceof Player player)) {
            messages.send(sender, "global.only-players");
            return;
        }
        if (!player.hasPermission(getPermission())) {
            messages.send(sender, "global.no-permission");
            return;
        }

        if (args.length < 2) {
            messages.send(sender, "commands.transactions.search-usage");
            return;
        }

        String query = args[1];
        new TransactionListMenu(plugin, player, TransactionListMenu.Direction.SENT, query).open();
    }

    private void handleTop(CommandSender sender, String[] args) {
        LanguageFile messages = plugin.getMessages();
        if (!sender.hasPermission(Permissions.ADMIN)) {
            messages.send(sender, "global.no-permission");
            return;
        }

        boolean topSenders = true;
        if (args.length >= 2) {
            if (args[1].equalsIgnoreCase("received")) {
                topSenders = false;
            } else if (!args[1].equalsIgnoreCase("sent")) {
                messages.send(sender, "commands.transactions.top-usage");
                return;
            }
        }

        int topLimit = plugin.getConfigManager().getMainConfig().getInt("transactions.top-limit", 10);
        TransactionService ts = plugin.getTransactionService();

        messages.send(sender, "commands.transactions.top-separator");
        messages.send(sender, topSenders ? "commands.transactions.top-title-sent" : "commands.transactions.top-title-received");
        sender.sendMessage("");

        if (topSenders) {
            ts.getTopSendersAsync(topLimit, records -> displayTop(sender, records, true));
        } else {
            ts.getTopReceiversAsync(topLimit, records -> displayTop(sender, records, false));
        }
    }

    private void displayTop(CommandSender sender, List<TransactionRecord> records, boolean senders) {
        LanguageFile messages = plugin.getMessages();
        if (records.isEmpty()) {
            messages.send(sender, "commands.transactions.top-empty");
            messages.send(sender, "commands.transactions.top-separator");
            return;
        }

        DecimalFormat df = new DecimalFormat(plugin.getConfigManager().getMainConfig()
                .getString("formatting.economy-format", "#,##0.00"));
        String direction = messages.raw(sender, senders
                ? "commands.transactions.top-direction-sent"
                : "commands.transactions.top-direction-received", "");

        int rank = 1;
        for (TransactionRecord rec : records) {
            // Ranking rows carry the number of payments in the timestamp.
            messages.send(sender, "commands.transactions.top-entry",
                    "{rank}", rank,
                    "{name}", rec.senderName(),
                    "{total}", df.format(rec.amount()),
                    "{count}", rec.timestamp(),
                    "{direction}", direction);
            rank++;
        }
        messages.send(sender, "commands.transactions.top-separator");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            completions.add("top");
            completions.add("search");
            if (sender.hasPermission(Permissions.ADMIN)) {
                for (Player online : Bukkit.getOnlinePlayers()) {
                    completions.add(online.getName());
                }
            }
            return filterTabCompletion(completions, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("top")) {
            return filterTabCompletion(List.of("sent", "received"), args[1]);
        }
        return List.of();
    }
}
