package dev.aurora.client.gui;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.module.HudModule;
import dev.aurora.client.modules.iface.Theme;
import dev.aurora.client.util.ColorUtil;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Drag HUD elements, scroll to resize, right-click to hide, click chips to re-enable. */
public class HudEditorScreen extends Screen {
    private static final int SNAP = 4;
    private final Screen parent;
    private HudModule dragging;
    private double grabX, grabY;
    private boolean snapX, snapY;
    private final List<int[]> chipBounds = new ArrayList<>();
    private final List<HudModule> chipModules = new ArrayList<>();

    public HudEditorScreen(Screen parent) {
        super(Text.literal("HUD Editor"));
        this.parent = parent;
    }

    @Override public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {}

    private Theme theme() { return AuroraClient.modules().get(Theme.class); }

    private HudModule at(double mx, double my) {
        List<HudModule> list = AuroraClient.modules().hudModules();
        for (int i = list.size() - 1; i >= 0; i--) {
            HudModule h = list.get(i);
            if (!h.isEnabled()) continue;
            int w = Math.round(h.width() * h.scale.f()), hh = Math.round(h.height() * h.scale.f());
            if (Render2D.hovered(mx, my, h.screenX(), h.screenY(), w, hh)) return h;
        }
        return null;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        Theme t = theme();
        ctx.fill(0, 0, width, height, 0x40000000);

        if (dragging != null) {
            float nx = (float) (mx - grabX), ny = (float) (my - grabY);
            int w = Math.round(dragging.width() * dragging.scale.f());
            int h = Math.round(dragging.height() * dragging.scale.f());
            snapX = false; snapY = false;
            if (Math.abs(nx + w / 2f - width / 2f) < SNAP) { nx = width / 2f - w / 2f; snapX = true; }
            if (Math.abs(ny + h / 2f - height / 2f) < SNAP) { ny = height / 2f - h / 2f; snapY = true; }
            if (nx < SNAP) nx = 0;
            if (ny < SNAP) ny = 0;
            if (nx + w > width - SNAP) nx = width - w;
            if (ny + h > height - SNAP) ny = height - h;
            dragging.setScreenPos(nx, ny);
            if (snapX) ctx.fill(width / 2, 0, width / 2 + 1, height, ColorUtil.fade(t.accent(), 0.6f));
            if (snapY) ctx.fill(0, height / 2, width, height / 2 + 1, ColorUtil.fade(t.accent(), 0.6f));
        }

        HudModule hovered = dragging != null ? dragging : at(mx, my);
        for (HudModule h : AuroraClient.modules().hudModules()) {
            if (!h.isEnabled()) continue;
            int x = h.screenX(), y = h.screenY();
            int w = Math.round(h.width() * h.scale.f()), hh = Math.round(h.height() * h.scale.f());
            boolean hov = h == hovered;
            Render2D.outline(ctx, x - 1, y - 1, w + 2, hh + 2, hov ? t.accent() : 0x80FFFFFF);
            if (hov) {
                String label = h.getName() + "  " + String.format("%.2fx", h.scale.get());
                int ly = y > 12 ? y - 11 : y + hh + 3;
                Render2D.roundRect(ctx, x - 1, ly - 2, Render2D.width(label) + 8, 11, 3, ColorUtil.fade(t.panel(), 0.95f));
                Render2D.text(ctx, label, x + 3, ly, t.text(), false);
            }
        }

        String help = "Drag to move  •  Scroll to resize  •  Right-click to hide  •  Esc to go back";
        int hw = Render2D.width(help) + 16;
        Render2D.roundRect(ctx, width / 2 - hw / 2, 6, hw, 16, 5, ColorUtil.fade(t.panel(), 0.92f));
        Render2D.centeredText(ctx, help, width / 2, 10, t.subtext(), false);

        chipBounds.clear();
        chipModules.clear();
        int cx = 8, cy = height - 22;
        for (HudModule h : AuroraClient.modules().hudModules()) {
            if (h.isEnabled()) continue;
            String s = "+ " + h.getName();
            int w = Render2D.width(s) + 12;
            if (cx + w > width - 8) { cx = 8; cy -= 18; }
            boolean hov = Render2D.hovered(mx, my, cx, cy, w, 14);
            Render2D.roundRect(ctx, cx, cy, w, 14, 4, hov ? ColorUtil.fade(t.accent(), 0.5f) : ColorUtil.fade(t.panel(), 0.92f));
            Render2D.text(ctx, s, cx + 6, cy + 3, t.text(), false);
            chipBounds.add(new int[]{cx, cy, w, 14});
            chipModules.add(h);
            cx += w + 4;
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        for (int i = 0; i < chipBounds.size(); i++) {
            int[] b = chipBounds.get(i);
            if (Render2D.hovered(mx, my, b[0], b[1], b[2], b[3])) {
                chipModules.get(i).setEnabled(true);
                return true;
            }
        }
        HudModule h = at(mx, my);
        if (h == null) return true;
        if (click.button() == 1) {
            h.setEnabled(false);
        } else if (click.button() == 0) {
            dragging = h;
            grabX = mx - h.screenX();
            grabY = my - h.screenY();
        } else if (click.button() == 2) {
            h.scale.reset();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontalAmount, double verticalAmount) {
        HudModule h = at(mx, my);
        if (h != null) {
            int x = h.screenX(), y = h.screenY();
            h.scale.set(h.scale.get() + Math.signum(verticalAmount) * 0.05);
            h.setScreenPos(x, y);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        AuroraClient.config().saveActive();
        client.setScreen(parent);
    }
}
