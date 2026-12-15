package dev.aurora.client.modules.hud;

import dev.aurora.client.module.HudModule;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.gui.DrawContext;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Clock extends HudModule {
    public final Settings.Mode format = add(new Settings.Mode("Format", "24h", "24h", "12h"));
    public final Settings.Bool seconds = add(new Settings.Bool("Seconds", false));
    public final Settings.Bool date = add(new Settings.Bool("Date", false));
    public final Settings.Bool blink = add(new Settings.Bool("Blinking Colon", true));

    public Clock() {
        super("Clock", "Real-world time", 0.995, 0.01, false);
    }

    private String value() {
        LocalDateTime now = LocalDateTime.now();
        String pattern = format.is("12h") ? (seconds.on() ? "h:mm:ss a" : "h:mm a") : (seconds.on() ? "HH:mm:ss" : "HH:mm");
        String t = now.format(DateTimeFormatter.ofPattern(pattern));
        if (blink.on() && !seconds.on() && now.getSecond() % 2 == 1) t = t.replace(':', ' ');
        if (date.on()) t = now.format(DateTimeFormatter.ofPattern("EEE d MMM")) + "  " + t;
        return t;
    }

    @Override public int width() { return Render2D.width(value().replace(' ', ':')) + 12; }
    @Override public int height() { return 15; }

    @Override
    public void draw(DrawContext ctx, float tickDelta, boolean editor) {
        drawBackground(ctx, width(), height());
        label(ctx, value(), 6, 4, text());
    }
}
