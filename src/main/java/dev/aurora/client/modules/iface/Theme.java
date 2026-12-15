package dev.aurora.client.modules.iface;

import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.ColorUtil;

/** Client-wide colour theme used by the ClickGUI, HUD accents and notifications. */
public class Theme extends Module {
    public final Settings.Mode preset = add(new Settings.Mode("Preset", "Midnight", "Midnight", "Frost", "Amethyst", "Sakura", "Graphite", "Custom"));
    public final Settings.Color accent = add(new Settings.Color("Accent", 0xFF8AB4FF));
    public final Settings.Color accent2 = add(new Settings.Color("Accent 2", 0xFFC18AFF));
    public final Settings.Color customBackground = add(new Settings.Color("Background", 0xF0101218, false, true), () -> preset.is("Custom"));
    public final Settings.Color customPanel = add(new Settings.Color("Panel", 0xFF171922, false, true), () -> preset.is("Custom"));
    public final Settings.Color customCard = add(new Settings.Color("Card", 0xFF1E212C, false, true), () -> preset.is("Custom"));
    public final Settings.Number guiOpacity = add(new Settings.Number("GUI Opacity", 0.96, 0.5, 1.0, 0.01));
    public final Settings.Number animationSpeed = add(new Settings.Number("Animation Speed", 1.0, 0.25, 3.0, 0.05, "x"));

    public Theme() {
        super("Theme", "Colours and style of the whole client", Category.INTERFACE, false, true);
        preset.onChange(this::applyPreset);
    }

    private void applyPreset() {
        switch (preset.get()) {
            case "Midnight" -> { accent.set(0xFF8AB4FF); accent2.set(0xFFC18AFF); }
            case "Frost" -> { accent.set(0xFF9FE7FF); accent2.set(0xFFFFFFFF); }
            case "Amethyst" -> { accent.set(0xFFB57BFF); accent2.set(0xFFFF7BD5); }
            case "Sakura" -> { accent.set(0xFFFF9CC7); accent2.set(0xFFFFD1E3); }
            case "Graphite" -> { accent.set(0xFFE0E0E0); accent2.set(0xFF8F8F8F); }
            default -> {}
        }
    }

    public int accent() { return accent.color(); }
    public int accent2() { return accent2.color(1500); }

    private int a(int c) { return ColorUtil.fade(c, guiOpacity.f()); }

    public int background() {
        return a(switch (preset.get()) {
            case "Frost" -> 0xF00E1620;
            case "Amethyst" -> 0xF0120E1A;
            case "Sakura" -> 0xF0181216;
            case "Graphite" -> 0xF0111111;
            case "Custom" -> customBackground.get();
            default -> 0xF00E0F14;
        });
    }

    public int panel() {
        return a(switch (preset.get()) {
            case "Frost" -> 0xFF14202C;
            case "Amethyst" -> 0xFF1A1424;
            case "Sakura" -> 0xFF221A1F;
            case "Graphite" -> 0xFF191919;
            case "Custom" -> customPanel.get();
            default -> 0xFF15171F;
        });
    }

    public int card() {
        return a(switch (preset.get()) {
            case "Frost" -> 0xFF1A2836;
            case "Amethyst" -> 0xFF221B2F;
            case "Sakura" -> 0xFF2B2127;
            case "Graphite" -> 0xFF222222;
            case "Custom" -> customCard.get();
            default -> 0xFF1C1F29;
        });
    }

    public int text() { return 0xFFF2F4F8; }
    public int subtext() { return 0xFF8D93A5; }
    public float speed() { return animationSpeed.f(); }
}
