package dev.aurora.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.aurora.client.util.ColorUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** All concrete setting types, kept together for easy browsing. */
public final class Settings {
    private Settings() {}

    public static class Bool extends Setting<Boolean> {
        public Bool(String name, boolean def) { super(name, def); }
        public boolean on() { return value; }
        public void toggle() { set(!value); }
        @Override public JsonElement save() { return new JsonPrimitive(value); }
        @Override public void load(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsBoolean(); }
    }

    public static class Number extends Setting<Double> {
        public final double min, max, step;
        private final boolean hidden;
        public final String suffix;

        public Number(String name, double def, double min, double max, double step) { this(name, def, min, max, step, "", false); }
        public Number(String name, double def, double min, double max, double step, String suffix) { this(name, def, min, max, step, suffix, false); }
        public Number(String name, double def, double min, double max, double step, String suffix, boolean hidden) {
            super(name, def);
            this.min = min; this.max = max; this.step = step; this.suffix = suffix; this.hidden = hidden;
        }

        @Override public void set(Double v) {
            double c = Math.max(min, Math.min(max, v));
            if (step > 0) c = Math.round(c / step) * step;
            super.set(Math.max(min, Math.min(max, c)));
        }

        public float f() { return value.floatValue(); }
        public int i() { return (int) Math.round(value); }
        public double fraction() { return (value - min) / (max - min); }
        public void setFraction(double f) { set(min + (max - min) * f); }

        public String display() {
            String s = step >= 1 ? String.valueOf(i()) : String.format(step >= 0.1 ? "%.1f" : "%.2f", value);
            return s + suffix;
        }

        @Override public boolean isHidden() { return hidden; }
        @Override public JsonElement save() { return new JsonPrimitive(value); }
        @Override public void load(JsonElement e) { if (e != null && e.isJsonPrimitive()) set(e.getAsDouble()); }
    }

    public static class Mode extends Setting<String> {
        private final List<String> modes;
        public Mode(String name, String def, String... modes) {
            super(name, def);
            this.modes = new ArrayList<>(Arrays.asList(modes));
        }
        public List<String> modes() { return modes; }
        public boolean is(String m) { return value.equalsIgnoreCase(m); }
        public void setModes(List<String> newModes) {
            modes.clear();
            modes.addAll(newModes);
            if (!modes.contains(value) && !modes.isEmpty()) value = modes.get(0);
        }
        @Override public JsonElement save() { return new JsonPrimitive(value); }
        @Override public void load(JsonElement e) {
            if (e != null && e.isJsonPrimitive() && (modes.contains(e.getAsString()) || modes.isEmpty())) value = e.getAsString();
        }
    }

    /** ARGB colour with optional animated rainbow (chroma). */
    public static class Color extends Setting<Integer> {
        public boolean rainbow;
        public final boolean allowRainbow;
        public final boolean allowAlpha;

        public Color(String name, int argb) { this(name, argb, true, true); }
        public Color(String name, int argb, boolean allowRainbow, boolean allowAlpha) {
            super(name, argb);
            this.allowRainbow = allowRainbow;
            this.allowAlpha = allowAlpha;
        }

        /** The colour to draw with right now (animated if rainbow is on). */
        public int color() { return color(0); }
        public int color(long offsetMs) {
            if (rainbow && allowRainbow) return ColorUtil.withAlpha(ColorUtil.rainbow(offsetMs, 0.75f, 1f), ColorUtil.alpha(value));
            return value;
        }

        public void setRainbow(boolean r) { rainbow = r && allowRainbow; fireChange(); }

        @Override public JsonElement save() {
            JsonObject o = new JsonObject();
            o.addProperty("argb", value);
            o.addProperty("rainbow", rainbow);
            return o;
        }
        @Override public void load(JsonElement e) {
            if (e != null && e.isJsonObject()) {
                JsonObject o = e.getAsJsonObject();
                if (o.has("argb")) value = o.get("argb").getAsInt();
                if (o.has("rainbow")) rainbow = o.get("rainbow").getAsBoolean() && allowRainbow;
            }
        }
    }

    public static class Text extends Setting<String> {
        public final int maxLength;
        public Text(String name, String def, int maxLength) { super(name, def); this.maxLength = maxLength; }
        @Override public JsonElement save() { return new JsonPrimitive(value); }
        @Override public void load(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsString(); }
    }

    /** GLFW key code, -1 = unbound. */
    public static class Key extends Setting<Integer> {
        public Key(String name, int def) { super(name, def); }
        @Override public JsonElement save() { return new JsonPrimitive(value); }
        @Override public void load(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsInt(); }
    }

    /** A clickable button. Not persisted. */
    public static class Action extends Setting<Boolean> {
        private final Runnable action;
        public Action(String name, Runnable action) { super(name, false); this.action = action; }
        public void run() { action.run(); }
        @Override public JsonElement save() { return JsonNull.INSTANCE; }
        @Override public void load(JsonElement e) {}
    }

    /** Read-only line of text (status display). Not persisted. */
    public static class Label extends Setting<String> {
        private final java.util.function.Supplier<String> supplier;
        public Label(String name, java.util.function.Supplier<String> supplier) { super(name, ""); this.supplier = supplier; }
        public String text() { return supplier.get(); }
        @Override public JsonElement save() { return JsonNull.INSTANCE; }
        @Override public void load(JsonElement e) {}
    }
}
