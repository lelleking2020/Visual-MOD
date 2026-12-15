package dev.aurora.client.module;

public enum Category {
    ANIMATIONS("Animations", "✨"),
    SKY("Sky", "☀"),
    EFFECTS("Effects", "✦"),
    COSMETICS("Cosmetics", "✦"),
    HUD("HUD", "▣"),
    WORLD("World", "⌂"),
    INTERFACE("Interface", "◆"),
    SETTINGS("Settings", "⚙");

    public final String display;
    public final String icon;

    Category(String display, String icon) {
        this.display = display;
        this.icon = icon;
    }
}
