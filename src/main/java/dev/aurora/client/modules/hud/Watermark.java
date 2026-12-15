package dev.aurora.client.modules.hud;

import dev.aurora.client.module.HudModule;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class Watermark extends HudModule {
    public final Settings.Text title = add(new Settings.Text("Text", "Aurora", 24));
    public final Settings.Mode style = add(new Settings.Mode("Style", "Wave", "Solid", "Gradient", "Rainbow", "Wave"));
    public final Settings.Bool useTheme = add(new Settings.Bool("Use Theme Colours", true));
    public final Settings.Color colorA = add(new Settings.Color("Colour 1", 0xFF8AB4FF), () -> !useTheme.on());
    public final Settings.Color colorB = add(new Settings.Color("Colour 2", 0xFFC18AFF), () -> !useTheme.on() && !style.is("Solid"));
    public final Settings.Bool showName = add(new Settings.Bool("Show Username", true));
    public final Settings.Bool showTime = add(new Settings.Bool("Show Time", false));
    public final Settings.Bool accentLine = add(new Settings.Bool("Accent Line", true));

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    public Watermark() {
        super("Watermark", "Your client name, styled", 0.005, 0.01, true);
    }

    private String suffix() {
        StringBuilder sb = new StringBuilder();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (showName.on() && mc.getSession() != null) sb.append("  ").append(mc.getSession().getUsername());
        if (showTime.on()) sb.append("  ").append(LocalTime.now().format(TIME));
        return sb.toString();
    }

    @Override public int width() { return Render2D.width(title.get()) + Render2D.width(suffix()) + 12; }
    @Override public int height() { return 16; }

    @Override
    public void draw(DrawContext ctx, float tickDelta, boolean editor) {
        int w = width(), h = height();
        drawBackground(ctx, w, h);
        int a = useTheme.on() ? accent() : colorA.color();
        int b = useTheme.on() ? accent2() : colorB.color(800);
        Render2D.styledText(ctx, title.get(), 6, 4, style.get(), a, b, shadow.on(), 1f);
        String suf = suffix();
        if (!suf.isEmpty()) label(ctx, suf, 6 + Render2D.width(title.get()), 4, mute(text()));
        if (accentLine.on()) Render2D.hGradient(ctx, 2, h - 1, w - 4, 1, a, b);
    }
}
