package dev.aurora.client.gui;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.module.Module;
import dev.aurora.client.modules.iface.NotificationSettings;
import dev.aurora.client.modules.iface.Theme;
import dev.aurora.client.util.Anim;
import dev.aurora.client.util.ColorUtil;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class Notifications {
    private static final List<Toast> toasts = new ArrayList<>();
    private static final Anim.Timer timer = new Anim.Timer();

    private Notifications() {}

    private static final class Toast {
        final String title, body;
        final boolean positive;
        final long created = System.currentTimeMillis();
        float slide = 0f;
        float y = -1;
        Toast(String title, String body, boolean positive) { this.title = title; this.body = body; this.positive = positive; }
    }

    public static void moduleToggled(Module m) {
        if (!AuroraClient.ready()) return;
        NotificationSettings s = AuroraClient.modules().get(NotificationSettings.class);
        if (s == null || !s.isEnabled() || !s.moduleToggles.on()) return;
        push(m.getName(), m.isEnabled() ? "Enabled" : "Disabled", m.isEnabled());
    }

    public static void push(String title, String body, boolean positive) {
        synchronized (toasts) {
            toasts.add(new Toast(title, body, positive));
            if (toasts.size() > 6) toasts.remove(0);
        }
    }

    public static void render(DrawContext ctx) {
        float dt = timer.tick();
        NotificationSettings s = AuroraClient.modules().get(NotificationSettings.class);
        if (s == null || !s.isEnabled()) { synchronized (toasts) { toasts.clear(); } return; }
        Theme theme = AuroraClient.modules().get(Theme.class);
        MinecraftClient mc = MinecraftClient.getInstance();
        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        long life = (long) (s.duration.get() * 1000);
        String pos = s.position.get();

        synchronized (toasts) {
            int index = 0;
            Iterator<Toast> it = toasts.iterator();
            while (it.hasNext()) {
                Toast t = it.next();
                long age = System.currentTimeMillis() - t.created;
                boolean leaving = age > life;
                t.slide = Anim.approach(t.slide, leaving ? 0f : 1f, 14f * theme.speed(), dt);
                if (leaving && t.slide < 0.02f) { it.remove(); continue; }

                int w = Math.max(110, Math.max(Render2D.width(t.title), Render2D.width(t.body)) + 34);
                int h = 30;
                int targetY = switch (pos) {
                    case "Top Right", "Top Center" -> 6 + index * (h + 4);
                    default -> sh - 6 - h - index * (h + 4);
                };
                t.y = t.y < 0 ? targetY : Anim.approach(t.y, targetY, 12f, dt);
                float e = Anim.easeOutCubic(t.slide);
                int x = switch (pos) {
                    case "Top Center" -> sw / 2 - w / 2;
                    default -> sw - 6 - w;
                };
                if (!pos.equals("Top Center")) x += Math.round((1 - e) * (w + 10));
                int y = Math.round(t.y) + (pos.equals("Top Center") ? Math.round((e - 1) * 20) : 0);

                int bg = ColorUtil.fade(theme.panel(), e);
                Render2D.roundRect(ctx, x, y, w, h, 5, bg);
                int dot = t.positive ? theme.accent() : 0xFFFF6B6B;
                Render2D.circle(ctx, x + 11, y + h / 2, 3, ColorUtil.fade(dot, e));
                Render2D.text(ctx, t.title, x + 22, y + 6, ColorUtil.fade(theme.text(), e), false);
                Render2D.text(ctx, t.body, x + 22, y + 17, ColorUtil.fade(theme.subtext(), e), false);
                if (s.progressBar.on()) {
                    float p = 1f - Math.min(1f, age / (float) life);
                    Render2D.rect(ctx, x + 4, y + h - 2, Math.round((w - 8) * p), 1, ColorUtil.fade(theme.accent(), e));
                }
                index++;
            }
        }
    }
}
