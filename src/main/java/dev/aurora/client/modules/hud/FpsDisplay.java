package dev.aurora.client.modules.hud;

import dev.aurora.client.module.HudModule;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.ColorUtil;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class FpsDisplay extends HudModule {
    public final Settings.Mode format = add(new Settings.Mode("Format", "FPS: 144", "FPS: 144", "144 FPS", "144"));
    public final Settings.Bool colorByValue = add(new Settings.Bool("Colour by FPS", false));
    public final Settings.Bool graph = add(new Settings.Bool("Mini Graph", false));

    private final int[] history = new int[40];
    private int head;
    private long lastSample;

    public FpsDisplay() {
        super("FPS", "Frames per second", 0.005, 0.07, true);
    }

    private String text(int fps) {
        return switch (format.get()) {
            case "144 FPS" -> fps + " FPS";
            case "144" -> String.valueOf(fps);
            default -> "FPS: " + fps;
        };
    }

    @Override public int width() { return Math.max(Render2D.width(text(9999)) + 10, graph.on() ? 50 : 0); }
    @Override public int height() { return graph.on() ? 30 : 15; }

    @Override
    public void draw(DrawContext ctx, float tickDelta, boolean editor) {
        int fps = MinecraftClient.getInstance().getCurrentFps();
        long now = System.currentTimeMillis();
        if (now - lastSample > 100) { history[head] = fps; head = (head + 1) % history.length; lastSample = now; }

        drawBackground(ctx, width(), height());
        int col = text();
        if (colorByValue.on()) col = fps >= 120 ? 0xFF7CFF9B : fps >= 60 ? 0xFFFFE07C : 0xFFFF7C7C;
        label(ctx, text(fps), 5, 4, col);

        if (graph.on()) {
            int max = 1;
            for (int v : history) max = Math.max(max, v);
            int gx = 5, gy = 16, gw = width() - 10, gh = 10;
            float step = gw / (float) history.length;
            for (int i = 0; i < history.length; i++) {
                int v = history[(head + i) % history.length];
                int bh = Math.max(1, Math.round(gh * v / (float) max));
                Render2D.rect(ctx, gx + Math.round(i * step), gy + gh - bh, Math.max(1, Math.round(step) - 0), bh,
                        ColorUtil.fade(accent(), 0.35f + 0.65f * i / history.length));
            }
        }
    }
}
