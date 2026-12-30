package dev.lumenhud;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

public final class HudConfig {
    public static final int MAX_TEMPLATE = 96;

    public boolean showHud = true;
    public boolean grid = true;
    public boolean sample;

    private final Map<Metric, Style> styles = new EnumMap<>(Metric.class);
    private final Path file;

    public HudConfig(Path file) {
        this.file = file;
        for (Metric metric : Metric.values()) {
            styles.put(metric, new Style(metric));
        }
    }

    public Style style(Metric metric) {
        return styles.get(metric);
    }

    public void load() {
        if (!Files.isRegularFile(file)) {
            return;
        }
        Properties p = new Properties();
        // InputStreamReader заменяет битые байты, а не бросает исключение
        try (Reader reader = new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8)) {
            p.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            LumenHud.LOG.warn("hud.properties повреждён, недостающие значения взяты по умолчанию: {}", e.toString());
        }
        showHud = bool(p, "general.showHud", showHud);
        grid = bool(p, "general.grid", grid);
        sample = bool(p, "general.sample", sample);
        for (Metric metric : Metric.values()) {
            Style s = styles.get(metric);
            String k = metric.key + ".";
            s.enabled = bool(p, k + "enabled", s.enabled);
            s.template = cut(p.getProperty(k + "template", s.template));
            s.size = integer(p, k + "size", s.size, 8, 44);
            s.opacity = integer(p, k + "opacity", s.opacity, 0, 100);
            s.color = color(p, k + "color", s.color);
            s.bold = bool(p, k + "bold", s.bold);
            s.tracking = integer(p, k + "tracking", s.tracking, -2, 8);
            s.shadow = bool(p, k + "shadow", s.shadow);
            s.outline = bool(p, k + "outline", s.outline);
            try {
                s.align = Style.Align.valueOf(p.getProperty(k + "align", s.align.name()).trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // остаётся значение по умолчанию
            }
            s.x = fraction(p, k + "x", s.x);
            s.y = fraction(p, k + "y", s.y);
            String font = p.getProperty(k + "font", s.font);
            if (!font.isBlank() && !font.contains("/") && !font.contains("\\") && !font.contains("..")) {
                s.font = font;
            }
            s.glow = bool(p, k + "glow", s.glow);
            s.glowColor = color(p, k + "glowColor", s.glowColor);
            s.glowRadius = integer(p, k + "glowRadius", s.glowRadius, 0, 40);
            s.glowIntensity = integer(p, k + "glowIntensity", s.glowIntensity, 0, 400);
            s.smallCaps = bool(p, k + "smallCaps", s.smallCaps);
            s.smallCapsScale = integer(p, k + "smallCapsScale", s.smallCapsScale, 50, 95);
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("general.showHud", String.valueOf(showHud));
        p.setProperty("general.grid", String.valueOf(grid));
        p.setProperty("general.sample", String.valueOf(sample));
        for (Metric metric : Metric.values()) {
            Style s = styles.get(metric);
            String k = metric.key + ".";
            p.setProperty(k + "enabled", String.valueOf(s.enabled));
            p.setProperty(k + "template", s.template);
            p.setProperty(k + "size", String.valueOf(s.size));
            p.setProperty(k + "opacity", String.valueOf(s.opacity));
            p.setProperty(k + "color", hex(s.color));
            p.setProperty(k + "bold", String.valueOf(s.bold));
            p.setProperty(k + "tracking", String.valueOf(s.tracking));
            p.setProperty(k + "shadow", String.valueOf(s.shadow));
            p.setProperty(k + "outline", String.valueOf(s.outline));
            p.setProperty(k + "align", s.align.name());
            p.setProperty(k + "x", String.valueOf(s.x));
            p.setProperty(k + "y", String.valueOf(s.y));
            p.setProperty(k + "font", s.font);
            p.setProperty(k + "glow", String.valueOf(s.glow));
            p.setProperty(k + "glowColor", hex(s.glowColor));
            p.setProperty(k + "glowRadius", String.valueOf(s.glowRadius));
            p.setProperty(k + "glowIntensity", String.valueOf(s.glowIntensity));
            p.setProperty(k + "smallCaps", String.valueOf(s.smallCaps));
            p.setProperty(k + "smallCapsScale", String.valueOf(s.smallCapsScale));
        }
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                p.store(writer, "Lumen HUD");
            }
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LumenHud.LOG.warn("Не удалось сохранить настройки: {}", e.toString());
        }
    }

    static String hex(int color) {
        return String.format(Locale.ROOT, "%06X", color & 0xFFFFFF);
    }

    /** Возвращает RGB или -1, если строка не является цветом. */
    static int parseHex(String value) {
        String v = value.trim();
        return v.matches("#?[0-9a-fA-F]{6}") ? Integer.parseInt(v.replace("#", ""), 16) : -1;
    }

    private static String cut(String value) {
        return value.length() > MAX_TEMPLATE ? value.substring(0, MAX_TEMPLATE) : value;
    }

    private static boolean bool(Properties p, String key, boolean def) {
        String v = p.getProperty(key, "").trim();
        return v.equals("true") || (!v.equals("false") && def);
    }

    private static int integer(Properties p, String key, int def, int min, int max) {
        try {
            return Math.clamp(Long.parseLong(p.getProperty(key, "").trim()), min, max);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static float fraction(Properties p, String key, float def) {
        try {
            float v = Float.parseFloat(p.getProperty(key, "").trim());
            return Float.isFinite(v) ? Math.clamp(v, 0f, 1f) : def;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static int color(Properties p, String key, int def) {
        int c = parseHex(p.getProperty(key, ""));
        return c < 0 ? def : c;
    }
}
