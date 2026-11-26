package com.example.announcer;

import com.example.announcer.AnnouncerPlugin.QuickEntry;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /qa  -> opens the dialog.   /qa <id> -> sends one directly.   /qa list -> shows ids. */
public final class QuickAnnounceCommand implements CommandExecutor, TabCompleter {

    private static final String PERMISSION = "announce.quick";

    private final AnnouncerPlugin plugin;

    public QuickAnnounceCommand(AnnouncerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (plugin.quickEntries().isEmpty()) {
            sender.sendMessage(Component.text("No quick announcements are configured in config.yml.", NamedTextColor.RED));
            return true;
        }

        if (args.length >= 1) {
            if (args[0].equalsIgnoreCase("list")) {
                sender.sendMessage(Component.text("Quick announcements: "
                        + String.join(", ", plugin.quickEntries().keySet()), NamedTextColor.GRAY));
                return true;
            }
            QuickEntry entry = plugin.quickEntries().get(args[0].toLowerCase(Locale.ROOT));
            if (entry == null) {
                sender.sendMessage(Component.text("Unknown quick announcement. Use /" + label + " list", NamedTextColor.RED));
                return true;
            }
            plugin.sendQuick(entry, AnnouncerPlugin.nameOf(sender));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("The dialog is for players. Use /" + label + " <id> from console.", NamedTextColor.RED));
            return true;
        }

        player.showDialog(buildDialog());
        return true;
    }

    private Dialog buildDialog() {
        var cfg = plugin.getConfig();
        int width = Math.max(1, Math.min(1024, cfg.getInt("quick-announcements.button-width", 150)));
        int columns = Math.max(1, cfg.getInt("quick-announcements.columns", 2));

        Component title = AnnouncerPlugin.MM.deserialize(
                cfg.getString("quick-announcements.dialog-title", "<gold><bold>Quick Announcements"));
        Component description = AnnouncerPlugin.MM.deserialize(
                cfg.getString("quick-announcements.dialog-description", "<gray>Click an announcement to broadcast it."));
        Component closeLabel = AnnouncerPlugin.MM.deserialize(
                cfg.getString("quick-announcements.close-button", "<red>Close"));

        List<ActionButton> buttons = new ArrayList<>();
        for (QuickEntry entry : plugin.quickEntries().values()) {
            Component label = AnnouncerPlugin.MM.deserialize(entry.button());
            Component tooltip = entry.tooltip().isBlank()
                    ? TextFormatter.parse(entry.text(), true, false)
                    : AnnouncerPlugin.MM.deserialize(entry.tooltip());

            DialogAction action = DialogAction.customClick((view, audience) -> {
                if (!(audience instanceof Player clicker)) {
                    return;
                }
                // Run on the main thread to be safe, and re-check permission on every click.
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!clicker.hasPermission(PERMISSION)) {
                        clicker.sendMessage(Component.text("You don't have permission to do that.", NamedTextColor.RED));
                        return;
                    }
                    plugin.sendQuick(entry, clicker.getName());
                });
            }, ClickCallback.Options.builder().uses(ClickCallback.UNLIMITED_USES).build());

            buttons.add(ActionButton.create(label, tooltip, width, action));
        }

        ActionButton close = ActionButton.create(closeLabel, null, width, null);

        return Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(title)
                        .canCloseWithEscape(true)
                        .body(List.of(DialogBody.plainMessage(description)))
                        .build())
                .type(DialogType.multiAction(buttons, close, columns)));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> options = new ArrayList<>(plugin.quickEntries().keySet());
        options.add("list");
        options.removeIf(o -> !o.startsWith(prefix));
        return options;
    }
}
