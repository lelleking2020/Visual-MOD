package dev.aurora.client.module;

import dev.aurora.client.modules.animations.SlowSwing;
import dev.aurora.client.modules.animations.Viewmodel;
import dev.aurora.client.modules.effects.TextInAir;
import dev.aurora.client.modules.hud.ArmorHud;
import dev.aurora.client.modules.hud.Clock;
import dev.aurora.client.modules.hud.Coordinates;
import dev.aurora.client.modules.hud.Crosshair;
import dev.aurora.client.modules.hud.FpsDisplay;
import dev.aurora.client.modules.hud.Keystrokes;
import dev.aurora.client.modules.hud.PotionHud;
import dev.aurora.client.modules.hud.SpotifyHud;
import dev.aurora.client.modules.hud.Watermark;
import dev.aurora.client.modules.iface.NotificationSettings;
import dev.aurora.client.modules.iface.Theme;
import dev.aurora.client.modules.settings.ClickGuiSettings;
import dev.aurora.client.modules.settings.Profiles;
import dev.aurora.client.modules.settings.SpotifyAccount;
import dev.aurora.client.modules.sky.TimeChanger;
import dev.aurora.client.modules.sky.WeatherChanger;
import dev.aurora.client.modules.world.BiomeColors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ModuleManager {
    private final List<Module> modules = new ArrayList<>();
    private final Map<Class<?>, Module> byClass = new HashMap<>();

    public void init() {
        // Animations
        register(new SlowSwing());
        register(new Viewmodel());
        // Sky
        register(new TimeChanger());
        register(new WeatherChanger());
        // Effects
        register(new TextInAir());
        // HUD
        register(new Watermark());
        register(new FpsDisplay());
        register(new Coordinates());
        register(new Clock());
        register(new Keystrokes());
        register(new ArmorHud());
        register(new PotionHud());
        register(new SpotifyHud());
        register(new Crosshair());
        // World
        register(new BiomeColors());
        // Interface
        register(new Theme());
        register(new NotificationSettings());
        // Settings
        register(new ClickGuiSettings());
        register(new Profiles());
        register(new SpotifyAccount());
    }

    private void register(Module m) {
        modules.add(m);
        byClass.put(m.getClass(), m);
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T get(Class<T> type) {
        return (T) byClass.get(type);
    }

    public List<Module> all() { return Collections.unmodifiableList(modules); }

    public List<Module> byCategory(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : modules) if (m.getCategory() == c) out.add(m);
        return out;
    }

    public List<HudModule> hudModules() {
        List<HudModule> out = new ArrayList<>();
        for (Module m : modules) if (m instanceof HudModule h) out.add(h);
        return out;
    }

    public List<Category> usedCategories() {
        List<Category> out = new ArrayList<>();
        for (Category c : Category.values()) if (!byCategory(c).isEmpty()) out.add(c);
        return out;
    }

    public List<Module> search(String query) {
        String q = query.toLowerCase(Locale.ROOT).trim();
        List<Module> out = new ArrayList<>();
        for (Module m : modules) {
            if (m.getName().toLowerCase(Locale.ROOT).contains(q)
                    || m.getDescription().toLowerCase(Locale.ROOT).contains(q)
                    || m.getCategory().display.toLowerCase(Locale.ROOT).contains(q)) {
                out.add(m);
            }
        }
        return out;
    }
}
