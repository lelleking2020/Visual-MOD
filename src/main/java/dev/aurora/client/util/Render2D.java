package dev.aurora.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** 2D drawing helpers built on DrawContext.fill so they work on every GUI scale. */
public final class Render2D {
    private Render2D() {}

    public static TextRenderer font() { return MinecraftClient.getInstance().textRenderer; }

    public static void rect(DrawContext c, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0 || ColorUtil.alpha(color) == 0) return;
        c.fill(x, y, x + w, y + h, color);
    }

    /** Anti-alias-free rounded rectangle drawn as horizontal spans (no overlapping alpha). */
    public static void roundRect(DrawContext c, int x, int y, int w, int h, int radius, int color) {
        if (w <= 0 || h <= 0 || ColorUtil.alpha(color) == 0) return;
        int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        if (r == 0) { rect(c, x, y, w, h, color); return; }
        c.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            c.fill(x + inset, y + h - 1 - i, x + w - inset, y + h - i, color);
        }
    }

    public static void outline(DrawContext c, int x, int y, int w, int h, int color) {
        rect(c, x, y, w, 1, color);
        rect(c, x, y + h - 1, w, 1, color);
        rect(c, x, y + 1, 1, h - 2, color);
        rect(c, x + w - 1, y + 1, 1, h - 2, color);
    }

    /** Horizontal gradient made of 1px columns (fine for small widths like bars). */
    public static void hGradient(DrawContext c, int x, int y, int w, int h, int left, int right) {
        if (w <= 0) return;
        for (int i = 0; i < w; i++) {
            c.fill(x + i, y, x + i + 1, y + h, ColorUtil.lerp(left, right, w == 1 ? 0 : i / (float) (w - 1)));
        }
    }

    public static void vGradient(DrawContext c, int x, int y, int w, int h, int top, int bottom) {
        c.fillGradient(x, y, x + w, y + h, top, bottom);
    }

    public static void circle(DrawContext c, int cx, int cy, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.round(Math.sqrt(Math.max(0, radius * radius - dy * dy)));
            c.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    public static void ring(DrawContext c, int cx, int cy, int radius, int thickness, int color) {
        int inner = Math.max(0, radius - thickness);
        for (int dy = -radius; dy <= radius; dy++) {
            int outerX = (int) Math.round(Math.sqrt(Math.max(0, radius * radius - dy * dy)));
            if (Math.abs(dy) >= inner) {
                c.fill(cx - outerX, cy + dy, cx + outerX + 1, cy + dy + 1, color);
            } else {
                int innerX = (int) Math.round(Math.sqrt(Math.max(0, inner * inner - dy * dy)));
                c.fill(cx - outerX, cy + dy, cx - innerX, cy + dy + 1, color);
                c.fill(cx + innerX + 1, cy + dy, cx + outerX + 1, cy + dy + 1, color);
            }
        }
    }

    public static void text(DrawContext c, String s, int x, int y, int color, boolean shadow) {
        if (ColorUtil.alpha(color) < 5) return;
        c.drawText(font(), s, x, y, color, shadow);
    }

    public static void centeredText(DrawContext c, String s, int cx, int y, int color, boolean shadow) {
        text(c, s, cx - font().getWidth(s) / 2, y, color, shadow);
    }

    public static int width(String s) { return font().getWidth(s); }

    /** Per-character coloured text. style: Solid / Gradient / Rainbow / Wave. */
    public static void styledText(DrawContext c, String s, int x, int y, String style, int colorA, int colorB, boolean shadow, float alpha) {
        if (style.equals("Solid")) {
            text(c, s, x, y, ColorUtil.fade(colorA, alpha), shadow);
            return;
        }
        int cx = x;
        int n = Math.max(1, s.length() - 1);
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            int col = switch (style) {
                case "Rainbow" -> ColorUtil.withAlpha(ColorUtil.rainbow(-i * 120L, 0.7f, 1f), ColorUtil.alpha(colorA));
                case "Wave" -> ColorUtil.wave(colorA, colorB, -i * 90L, 2200);
                default -> ColorUtil.lerp(colorA, colorB, i / (float) n);
            };
            text(c, ch, cx, y, ColorUtil.fade(col, alpha), shadow);
            cx += font().getWidth(ch);
        }
    }

    public static boolean hovered(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }
}
