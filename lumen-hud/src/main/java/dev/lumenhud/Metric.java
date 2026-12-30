package dev.lumenhud;

public enum Metric {
    FPS("fps", "FPS", "{value} FPS", "144", 0.01f),
    PING("ping", "Пинг", "ПИНГ: {value} МС", "42", 0.07f),
    TIME("time", "Время", "ВРЕМЯ: {value}", "12:34:56", 0.13f);

    public final String key;
    public final String title;
    public final String template;
    public final String sample;
    public final float y;

    Metric(String key, String title, String template, String sample, float y) {
        this.key = key;
        this.title = title;
        this.template = template;
        this.sample = sample;
        this.y = y;
    }
}
