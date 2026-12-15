package dev.aurora.client.module;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.modules.iface.Theme;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.ColorUtil;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** A movable, scalable HUD element. Positions are stored as screen fractions so they survive resolution changes. */
public abstract class HudModule extends Module {
    public final Settings.Number posX;
    public final Settings.Number posY;
    public final Settings.Number scale;
    public final Settings.Bool background;
    public final Settings.Color backgroundColor;
    public final Settings.Number cornerRadius;
    public final Settings.Color textColor;
    public final Settings.Bool shadow;

    protected HudModule(String name, String description, double defX, double defY, boolean enabledByDefault) {
        super(name, description, Category.HUD, true, enabledByDefault);
        posX = add(new Settings.Number("x", defX, 0, 1, 0, "", true));
        posY = add(new Settings.Number("y", defY, 0, 1, 0, "", true));
        scale = add(new Settings.Number("Scale", 1.0, 0.5, 2.5, 0.05, "x"));
        background = add(new Settings.Bool("Background", true));
        backgroundColor = add(new Settings.Color("Background Color", 0x90101218), background::on);
        cornerRadius = add(new Settings.Number("Corner Radius", 4, 0, 8, 1), background::on);
        textColor = add(new Settings.Color("Text Color", 0xFFFFFFFF));
        shadow = add(new Settings.Bool("Text Shadow", true));
    }

    /** Unscaled width/height of the element's content box. */
    public abstract int width();
    public abstract int height();

    /** Draw at (0,0) in element space; the HUD renderer applies translation and scale. */
    public abstract void draw(DrawContext ctx, float tickDelta, boolean editor);

    public int screenX() {
        MinecraftClient mc = MinecraftClient.getInstance();
        float free = mc.getWindow().getScaledWidth() - width() * scale.f();
        return Math.round(Math.max(0, free) * posX.f());
    }

    public int screenY() {
        MinecraftClient mc = MinecraftClient.getInstance();
        float free = mc.getWindow().getScaledHeight() - height() * scale.f();
        return Math.round(Math.max(0, free) * posY.f());
    }

    public void setScreenPos(float x, float y) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float freeX = mc.getWindow().getScaledWidth() - width() * scale.f();
        float freeY = mc.getWindow().getScaledHeight() - height() * scale.f();
        posX.set(freeX <= 0 ? 0.0 : (double) Math.max(0f, Math.min(1f, x / freeX)));
        posY.set(freeY <= 0 ? 0.0 : (double) Math.max(0f, Math.min(1f, y / freeY)));
    }

    protected void drawBackground(DrawContext ctx, int w, int h) {
        if (background.on()) Render2D.roundRect(ctx, 0, 0, w, h, cornerRadius.i(), backgroundColor.color());
    }

    protected int text() { return textColor.color(); }

    protected int accent() {
        Theme t = AuroraClient.modules().get(Theme.class);
        return t != null ? t.accent() : 0xFF8AB4FF;
    }

    protected int accent2() {
        Theme t = AuroraClient.modules().get(Theme.class);
        return t != null ? t.accent2() : 0xFFC18AFF;
    }

    protected void label(DrawContext ctx, String s, int x, int y, int color) {
        Render2D.text(ctx, s, x, y, color, shadow.on());
    }

    protected static int mute(int color) { return ColorUtil.fade(color, 0.65f); }
}
