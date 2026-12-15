package dev.aurora.client.modules.hud;

import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Replaces the vanilla crosshair's look. Same position and visibility rules, different shape. */
public class Crosshair extends Module {
    public final Settings.Mode style = add(new Settings.Mode("Style", "Plus", "Plus", "Plus + Dot", "Dot", "Circle", "Circle + Dot", "X", "T"));
    public final Settings.Color color = add(new Settings.Color("Colour", 0xFFFFFFFF));
    public final Settings.Number length = add(new Settings.Number("Length", 4, 1, 12, 1, "px"));
    public final Settings.Number gap = add(new Settings.Number("Gap", 2, 0, 8, 1, "px"));
    public final Settings.Number thickness = add(new Settings.Number("Thickness", 1, 1, 4, 1, "px"));
    public final Settings.Number dotSize = add(new Settings.Number("Dot Size", 1, 1, 4, 1, "px"));
    public final Settings.Bool outline = add(new Settings.Bool("Outline", true));
    public final Settings.Color outlineColor = add(new Settings.Color("Outline Colour", 0xA0000000), outline::on);

    public Crosshair() {
        super("Crosshair", "Custom crosshair shape and colour", Category.HUD);
    }

    public void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!mc.options.getPerspective().isFirstPerson()) return;
        int cx = mc.getWindow().getScaledWidth() / 2;
        int cy = mc.getWindow().getScaledHeight() / 2;
        String s = style.get();
        if (outline.on()) shape(ctx, s, cx, cy, outlineColor.color(), 1);
        shape(ctx, s, cx, cy, color.color(), 0);
    }

    private void shape(DrawContext ctx, String s, int cx, int cy, int col, int grow) {
        int len = length.i(), g = gap.i(), t = thickness.i();
        int half = t / 2;
        if (s.startsWith("Plus") || s.equals("T")) {
            // left, right, bottom, (top unless T)
            bar(ctx, cx - g - len, cy - half, len, t, col, grow);
            bar(ctx, cx + g + (t % 2 == 0 ? 0 : 1), cy - half, len, t, col, grow);
            bar(ctx, cx - half, cy + g + (t % 2 == 0 ? 0 : 1), t, len, col, grow);
            if (!s.equals("T")) bar(ctx, cx - half, cy - g - len, t, len, col, grow);
        }
        if (s.startsWith("Circle")) {
            Render2D.ring(ctx, cx, cy, g + len / 2 + grow, t + grow * 2, col);
        }
        if (s.equals("X")) {
            for (int i = g; i < g + len; i++) {
                for (int sx = -1; sx <= 1; sx += 2)
                    for (int sy = -1; sy <= 1; sy += 2)
                        bar(ctx, cx + sx * i - half, cy + sy * i - half, t, t, col, grow);
            }
        }
        if (s.endsWith("Dot") || s.equals("Dot")) {
            int d = dotSize.i();
            bar(ctx, cx - d / 2, cy - d / 2, d, d, col, grow);
        }
    }

    private static void bar(DrawContext ctx, int x, int y, int w, int h, int col, int grow) {
        Render2D.rect(ctx, x - grow, y - grow, w + grow * 2, h + grow * 2, col);
    }
}
