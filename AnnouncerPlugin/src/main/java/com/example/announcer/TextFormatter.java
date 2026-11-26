package com.example.announcer;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns raw player text into a Component.
 * Text is WHITE unless the sender adds MiniMessage tags or color codes.
 */
public final class TextFormatter {

    private static final MiniMessage FULL = MiniMessage.miniMessage();

    /** Colors, decorations, gradients etc. only - no click/hover/insertion/font/keybind. */
    private static final MiniMessage SAFE = MiniMessage.builder()
            .tags(TagResolver.resolver(
                    StandardTags.color(),
                    StandardTags.decorations(),
                    StandardTags.gradient(),
                    StandardTags.rainbow(),
                    StandardTags.transition(),
                    StandardTags.reset(),
                    StandardTags.newline()))
            .build();

    private static final Pattern HEX = Pattern.compile("(?i)[&§]#([0-9a-f]{6})");
    private static final Pattern LEGACY = Pattern.compile("(?i)[&§]([0-9a-fk-or])");

    private static final Map<Character, String> LEGACY_TAGS = Map.ofEntries(
            Map.entry('0', "<reset><black>"),
            Map.entry('1', "<reset><dark_blue>"),
            Map.entry('2', "<reset><dark_green>"),
            Map.entry('3', "<reset><dark_aqua>"),
            Map.entry('4', "<reset><dark_red>"),
            Map.entry('5', "<reset><dark_purple>"),
            Map.entry('6', "<reset><gold>"),
            Map.entry('7', "<reset><gray>"),
            Map.entry('8', "<reset><dark_gray>"),
            Map.entry('9', "<reset><blue>"),
            Map.entry('a', "<reset><green>"),
            Map.entry('b', "<reset><aqua>"),
            Map.entry('c', "<reset><red>"),
            Map.entry('d', "<reset><light_purple>"),
            Map.entry('e', "<reset><yellow>"),
            Map.entry('f', "<reset><white>"),
            Map.entry('k', "<obfuscated>"),
            Map.entry('l', "<bold>"),
            Map.entry('m', "<strikethrough>"),
            Map.entry('n', "<underlined>"),
            Map.entry('o', "<italic>"),
            Map.entry('r', "<reset>"));

    private TextFormatter() {
    }

    /**
     * @param allowFormatting allow MiniMessage tags + & / § color codes
     * @param allowEvents     allow click / hover / insertion etc. (only matters if allowFormatting)
     */
    public static Component parse(String input, boolean allowFormatting, boolean allowEvents) {
        String s = input;

        if (!allowFormatting) {
            // Strip any chance of tags or color codes being interpreted.
            s = FULL.escapeTags(s);
            s = LEGACY.matcher(s).replaceAll(r -> Matcher.quoteReplacement(r.group()));
            return SAFE.deserialize(s).colorIfAbsent(NamedTextColor.WHITE);
        }

        s = legacyToMiniMessage(s);
        MiniMessage mm = allowEvents ? FULL : SAFE;
        return mm.deserialize(s).colorIfAbsent(NamedTextColor.WHITE);
    }

    private static String legacyToMiniMessage(String in) {
        String s = HEX.matcher(in).replaceAll(
                r -> Matcher.quoteReplacement("<reset><#" + r.group(1) + ">"));
        return LEGACY.matcher(s).replaceAll(r -> {
            char c = Character.toLowerCase(r.group(1).charAt(0));
            return Matcher.quoteReplacement(LEGACY_TAGS.getOrDefault(c, r.group()));
        });
    }
}
