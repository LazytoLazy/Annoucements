package com.example.announcer;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** /announce <type> <text...>   |   /announce reload */
public final class AnnounceCommand implements CommandExecutor, TabCompleter {

    private final AnnouncerPlugin plugin;

    public AnnounceCommand(AnnouncerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("announce.reload")) {
                sender.sendMessage(Component.text("You don't have permission to do that.", NamedTextColor.RED));
                return true;
            }
            plugin.loadSettings();
            sender.sendMessage(Component.text("Announcer reloaded. Types: " + String.join(", ", plugin.types().keySet())
                    + " | Quick announcements: " + plugin.quickEntries().size(), NamedTextColor.GREEN));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /" + label + " <type> <text>", NamedTextColor.RED));
            sender.sendMessage(Component.text("Types: " + String.join(", ", plugin.types().keySet()), NamedTextColor.GRAY));
            return true;
        }

        String type = args[0].toLowerCase(Locale.ROOT);
        if (!plugin.types().containsKey(type)) {
            sender.sendMessage(Component.text("Unknown type '" + args[0] + "'. Available: "
                    + String.join(", ", plugin.types().keySet()), NamedTextColor.RED));
            return true;
        }

        String raw = String.join(" ", Arrays.copyOfRange(args, 1, args.length));

        boolean canFormat = sender.hasPermission("announce.format");
        boolean canEvents = canFormat && sender.hasPermission("announce.format.events");
        Component text = TextFormatter.parse(raw, canFormat, canEvents);

        plugin.broadcast(type, text, AnnouncerPlugin.nameOf(sender));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> options = new ArrayList<>(plugin.types().keySet());
        if (sender.hasPermission("announce.reload")) {
            options.add("reload");
        }
        options.removeIf(o -> !o.startsWith(prefix));
        return options;
    }
}
