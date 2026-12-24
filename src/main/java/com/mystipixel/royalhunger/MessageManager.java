package com.mystipixel.royalhunger;

import com.mystipixel.royalcommon.config.BadYamlException;
import com.mystipixel.royalcommon.config.ConfigFile;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Chat text from {@code messages.yml}. The jar's copy backs every missing key; blank text silences a
 * message.
 */
final class MessageManager {

    private final ConfigFile file;
    private YamlConfiguration shipped;

    MessageManager(Plugin plugin) {
        this.file = ConfigFile.of(plugin, "messages.yml").build();
        try {
            file.load();
        } catch (BadYamlException e) {
            // only chat text: carry on with the shipped lines until the file is fixed and reloaded
            plugin.getLogger().severe(e.getMessage() + ". The built-in messages are used until it is fixed and reloaded.");
            useShipped(plugin);
        }
    }

    private void useShipped(Plugin plugin) {
        try (InputStream in = plugin.getResource("messages.yml")) {
            if (in != null) {
                shipped = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    ConfigFile file() {
        return file;
    }

    // the shipped copy steps in only until messages.yml has loaded once
    private String raw(String key) {
        YamlConfiguration loaded = file.yaml();
        return shipped != null && !file.fromFile() ? shipped.getString(key) : loaded.getString(key);
    }

    /**
     * One coloured line, with {@code %name%} placeholders given as alternating name/value pairs (names
     * without %). Colour codes are applied before the values go in, so a value's own text is never recoloured.
     */
    public String get(String key, String... replacements) {
        String raw = raw(key);
        return raw == null ? "" : fill(ChatColor.translateAlternateColorCodes('&', raw), replacements);
    }

    public void send(CommandSender target, String key, String... replacements) {
        String text = get(key, replacements);
        if (!text.isBlank()) {
            target.sendMessage(text);
        }
    }

    // one pass, so a value that itself contains %name% is never expanded again
    static String fill(String raw, String... replacements) {
        if (replacements.length == 0) {
            return raw;
        }
        StringBuilder out = new StringBuilder(raw.length() + 16);
        int i = 0;
        while (true) {
            int start = raw.indexOf('%', i);
            int end = start < 0 ? -1 : raw.indexOf('%', start + 1);
            if (end < 0) {
                break;
            }
            int index = indexOf(raw.substring(start + 1, end), replacements);
            if (index < 0) {
                out.append(raw, i, end);
                i = end;
            } else {
                out.append(raw, i, start).append(replacements[index + 1]);
                i = end + 1;
            }
        }
        return out.append(raw, i, raw.length()).toString();
    }

    private static int indexOf(String name, String... replacements) {
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            if (replacements[i].equals(name)) {
                return i;
            }
        }
        return -1;
    }
}
