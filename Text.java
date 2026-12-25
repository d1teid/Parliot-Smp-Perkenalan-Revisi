package id.parliot.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Input checks and safe building of text components inside commands. */
final class Text {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern ARMOR = Pattern.compile(
            ".*(_helmet|_chestplate|_leggings|_boots|_armor|_head|_skull|_harness)|elytra|carved_pumpkin|air");
    private static final Set<String> ITEMS = loadItems();

    static boolean validName(String s) {
        return s != null && NAME.matcher(s).matches();
    }

    /** A vanilla item id without namespace, or null if unknown or wearable armor. */
    static String heldItem(String s) {
        String id = s.toLowerCase(Locale.ROOT);
        if (id.startsWith("minecraft:")) id = id.substring("minecraft:".length());
        return ITEMS.contains(id) && !ARMOR.matcher(id).matches() ? id : null;
    }

    static String clean(String s, int max) {
        String out = s.replaceAll("[\\p{Cc}\u00a7]", "").trim();
        return out.length() > max ? out.substring(0, max) : out;
    }

    static String quote(String s) {
        return "\"" + clean(s, 200).replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    static String component(String text, String color) {
        return "{text:" + quote(text) + ",color:" + quote(color) + "}";
    }

    /** Green to yellow, one colour per letter. */
    static String gradient(String text) {
        StringBuilder out = new StringBuilder("[");
        int n = Math.max(1, text.length() - 1);
        for (int i = 0; i < text.length(); i++) {
            if (i > 0) out.append(',');
            out.append("{text:").append(quote("x").replace("x", String.valueOf(text.charAt(i))))
                    .append(",color:\"").append(gradientColor((double) i / n)).append("\",bold:true}");
        }
        return out.append(']').toString();
    }

    static String gradientColor(double f) {
        int r = (int) Math.round(0x00 + f * 0xFF);
        int g = (int) Math.round(0xD0 + f * (0xE6 - 0xD0));
        int b = (int) Math.round(0x40 - f * 0x40);
        return String.format("#%02X%02X%02X", r, g, b);
    }

    private static Set<String> loadItems() {
        try (InputStream in = Text.class.getResourceAsStream("/parliot/items.txt")) {
            if (in == null) throw new IllegalStateException("parliot/items.txt missing from jar");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            Set<String> out = new HashSet<>();
            for (String line; (line = r.readLine()) != null; ) out.add(line.trim());
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
