package dev.aurora.client.setting;

import com.google.gson.JsonElement;

import java.util.Objects;
import java.util.function.BooleanSupplier;

/** A single configurable value shown in the ClickGUI and saved in profiles. */
public abstract class Setting<T> {
    private final String name;
    protected T value;
    protected final T defaultValue;
    private BooleanSupplier visibility = () -> true;
    private Runnable listener;

    protected Setting(String name, T defaultValue) {
        this.name = name;
        this.value = defaultValue;
        this.defaultValue = defaultValue;
    }

    public String getName() { return name; }
    public T get() { return value; }

    public void set(T newValue) {
        if (!Objects.equals(newValue, value)) {
            value = newValue;
            fireChange();
        }
    }

    protected void fireChange() {
        if (listener != null) listener.run();
    }

    public void reset() { set(defaultValue); }
    public boolean isVisible() { return visibility.getAsBoolean(); }
    public void setVisibility(BooleanSupplier supplier) { this.visibility = supplier; }
    public void onChange(Runnable r) { this.listener = r; }

    /** Settings that are stored but never drawn in the GUI (e.g. HUD positions). */
    public boolean isHidden() { return false; }

    public abstract JsonElement save();
    public abstract void load(JsonElement element);
}
