package com.example.announcer;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AnnouncerPlugin extends JavaPlugin {

    public static final MiniMessage MM = MiniMessage.miniMessage();

    /** A preset shown as a button in the /qa dialog. */
    public record QuickEntry(String id, String button, String tooltip, String type, String text) {
    }

    private final Map<String, String> types = new LinkedHashMap<>();
    private final Map<String, QuickEntry> quickEntries = new LinkedHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();

        AnnounceCommand announce = new AnnounceCommand(this);
        bind("announce", announce, announce);

        QuickAnnounceCommand quick = new QuickAnnounceCommand(this);
        bind("quickannounce", quick, quick);
    }

    private void bind(String name, CommandExecutor executor, TabCompleter completer) {
        PluginCommand cmd = getCommand(name);
        if (cmd == null) {
            getLogger().severe("Command '" + name + "' is missing from plugin.yml!");
            return;
        }
        cmd.setExecutor(executor);
        cmd.setTabCompleter(completer);
    }

    // ───────────────────────────── config ─────────────────────────────

    public void loadSettings() {
        reloadConfig();
        types.clear();
        quickEntries.clear();

        ConfigurationSection typeSection = getConfig().getConfigurationSection("types");
        if (typeSection != null) {
            for (String key : typeSection.getKeys(false)) {
                String title = typeSection.getString(key);
                if (title == null || title.isBlank()) {
                    continue;
                }
                if (key.chars().anyMatch(Character::isWhitespace)) {
                    getLogger().warning("Type '" + key + "' contains a space and can't be typed in a command. Skipped.");
                    continue;
                }
                types.put(key.toLowerCase(Locale.ROOT), title);
            }
        }
        if (types.isEmpty()) {
            getLogger().warning("No valid types in config.yml - using a built-in 'regular' type.");
            types.put("regular", "<aqua>ᴀɴɴᴏᴜɴᴄᴇᴍᴇɴᴛ");
        }

        ConfigurationSection entries = getConfig().getConfigurationSection("quick-announcements.entries");
        if (entries != null) {
            for (String id : entries.getKeys(false)) {
                ConfigurationSection e = entries.getConfigurationSection(id);
                if (e == null) {
                    continue;
                }
                String type = e.getString("type", "regular").toLowerCase(Locale.ROOT);
                String text = e.getString("text", "");
                if (text.isBlank()) {
                    getLogger().warning("Quick announcement '" + id + "' has no text. Skipped.");
                    continue;
                }
                if (!types.containsKey(type)) {
                    getLogger().warning("Quick announcement '" + id + "' uses unknown type '" + type + "'. Skipped.");
                    continue;
                }
                quickEntries.put(id.toLowerCase(Locale.ROOT), new QuickEntry(
                        id.toLowerCase(Locale.ROOT),
                        e.getString("button", id),
                        e.getString("tooltip", ""),
                        type,
                        text));
            }
        }
    }

    public Map<String, String> types() {
        return types;
    }

    public Map<String, QuickEntry> quickEntries() {
        return quickEntries;
    }

    // ───────────────────────────── broadcasting ─────────────────────────────

    /** Sends a quick-announcement preset on behalf of a player. */
    public void sendQuick(QuickEntry entry, String userName) {
        // Presets are written by admins, so full formatting is always allowed.
        Component text = TextFormatter.parse(entry.text(), true, true);
        broadcast(entry.type(), text, userName);
    }

    /** Shows the title, the chat version and plays the sound for everyone online. */
    public void broadcast(String typeKey, Component text, String userName) {
        String rawTitle = types.get(typeKey.toLowerCase(Locale.ROOT));
        if (rawTitle == null) {
            return;
        }
        Component titleComponent = MM.deserialize(rawTitle);

        // On-screen title
        if (getConfig().getBoolean("title.enabled", true)) {
            Title.Times times = Title.Times.times(
                    ticks(getConfig().getInt("title.fade-in", 10)),
                    ticks(getConfig().getInt("title.stay", 80)),
                    ticks(getConfig().getInt("title.fade-out", 20)));
            getServer().showTitle(Title.title(titleComponent, text, times));
        }

        // Chat version
        if (getConfig().getBoolean("chat.enabled", true)) {
            getServer().sendMessage(buildChat(titleComponent, text, userName));
        }

        // Sound
        if (getConfig().getBoolean("sound.enabled", true)) {
            try {
                getServer().playSound(Sound.sound(
                        Key.key(getConfig().getString("sound.name", "minecraft:block.note_block.pling")),
                        Sound.Source.MASTER,
                        (float) getConfig().getDouble("sound.volume", 1.0),
                        (float) getConfig().getDouble("sound.pitch", 1.0)));
            } catch (RuntimeException ex) {
                getLogger().warning("Invalid sound in config.yml: " + ex.getMessage());
            }
        }
    }

    private Component buildChat(Component title, Component text, String userName) {
        List<String> lines = getConfig().getStringList("chat.format");
        if (lines.isEmpty()) {
            lines = List.of("<separator>", "<title>", "<message>", "<gray>-<user>", "<separator>");
        }
        String separator = getConfig().getString("chat.separator", "<dark_gray>----------------------------------------");

        TagResolver resolver = TagResolver.resolver(
                Placeholder.component("title", title),
                Placeholder.component("message", text),
                Placeholder.unparsed("user", userName),
                Placeholder.parsed("separator", separator));

        List<Component> built = new ArrayList<>();
        for (String line : lines) {
            built.add(MM.deserialize(line, resolver));
        }
        return Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), built);
    }

    private static Duration ticks(int ticks) {
        return Duration.ofMillis(Math.max(0, ticks) * 50L);
    }

    /** Convenience for command classes. */
    public static String nameOf(org.bukkit.command.CommandSender sender) {
        return sender instanceof Player p ? p.getName() : "Console";
    }
}
