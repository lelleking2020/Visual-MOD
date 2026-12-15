package dev.aurora.client.module;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aurora.client.gui.Notifications;
import dev.aurora.client.setting.Setting;
import dev.aurora.client.setting.Settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;

public abstract class Module {
    private final String name;
    private final String description;
    private final Category category;
    private final boolean toggleable;
    private boolean enabled;
    private final List<Setting<?>> settings = new ArrayList<>();
    public final Settings.Key keybind;

    protected Module(String name, String description, Category category) {
        this(name, description, category, true, false);
    }

    protected Module(String name, String description, Category category, boolean toggleable, boolean enabledByDefault) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.toggleable = toggleable;
        this.enabled = !toggleable || enabledByDefault;
        this.keybind = new Settings.Key("Keybind", -1);
        if (toggleable) settings.add(keybind);
    }

    protected <S extends Setting<?>> S add(S setting) {
        // keep the keybind as the last entry
        int idx = toggleable ? settings.size() - 1 : settings.size();
        settings.add(Math.max(0, idx), setting);
        return setting;
    }

    protected <S extends Setting<?>> S add(S setting, BooleanSupplier visibleWhen) {
        setting.setVisibility(visibleWhen);
        return add(setting);
    }

    public String getName() { return name; }
    public String getDescription() { return description; }
    public Category getCategory() { return category; }
    public boolean isToggleable() { return toggleable; }
    public boolean isEnabled() { return enabled; }
    public List<Setting<?>> getSettings() { return Collections.unmodifiableList(settings); }

    public void toggle() { setEnabled(!enabled); }

    public void setEnabled(boolean value) {
        if (!toggleable || value == enabled) return;
        enabled = value;
        if (value) onEnable(); else onDisable();
        Notifications.moduleToggled(this);
    }

    protected void onEnable() {}
    protected void onDisable() {}
    /** Called every client tick while enabled. */
    public void onTick() {}

    public JsonObject save() {
        JsonObject o = new JsonObject();
        o.addProperty("enabled", enabled);
        JsonObject s = new JsonObject();
        for (Setting<?> setting : settings) {
            JsonElement e = setting.save();
            if (e != null && !e.isJsonNull()) s.add(setting.getName(), e);
        }
        o.add("settings", s);
        return o;
    }

    public void load(JsonObject o) {
        if (o.has("settings")) {
            JsonObject s = o.getAsJsonObject("settings");
            for (Setting<?> setting : settings) {
                if (s.has(setting.getName())) {
                    try { setting.load(s.get(setting.getName())); } catch (Exception ignored) {}
                }
            }
        }
        if (toggleable && o.has("enabled")) {
            boolean e = o.get("enabled").getAsBoolean();
            if (e != enabled) {
                enabled = e;
                if (e) onEnable(); else onDisable();
            }
        }
        onLoaded();
    }

    /** Hook for modules that need to react after a profile is applied. */
    protected void onLoaded() {}
}
