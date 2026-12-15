package dev.aurora.client.gui;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.module.ModuleManager;
import dev.aurora.client.modules.iface.Theme;
import dev.aurora.client.modules.settings.ClickGuiSettings;
import dev.aurora.client.modules.settings.Profiles;
import dev.aurora.client.setting.Setting;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.Anim;
import dev.aurora.client.util.ColorUtil;
import dev.aurora.client.util.KeyNames;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;

/**
 * Immediate-mode ClickGUI: every frame lays out and draws the UI and records clickable regions,
 * which input handlers then test against. Keeps animation state per module.
 */
public class ClickGuiScreen extends Screen {
    private static final int W = 480, H = 300, SIDEBAR = 118, HEADER = 32;

    private final ModuleManager mm = AuroraClient.modules();
    private final Theme theme = mm.get(Theme.class);
    private final ClickGuiSettings cfg = mm.get(ClickGuiSettings.class);
    private final Anim.Timer timer = new Anim.Timer();

    private Category selected;
    private String search = "";
    private boolean searchFocused;
    private float open = 0f;
    private boolean closing;
    private float scroll, scrollTarget, catBarY = -1;
    private final Map<Module, Float> toggleAnim = new HashMap<>();
    private final Map<Module, Float> expandAnim = new HashMap<>();
    private final Set<Module> expanded = new HashSet<>();

    private final List<Region> regions = new ArrayList<>();
    private final Deque<int[]> clips = new ArrayDeque<>();
    private Drag drag;
    private Settings.Text focusedText;
    private Settings.Key binding;
    private Settings.Mode dropdown;
    private int ddX, ddY, ddW;
    private Settings.Color colorOpen;
    private final float[] hsb = new float[3];
    private int editAlpha = 255;
    private float scale = 1f, alphaMul = 1f, dt;
    private double mouseX, mouseY;

    private record Region(int x, int y, int w, int h, boolean overlay, IntConsumer action) {}
    private record Drag(int x, int w, DoubleConsumer onFraction) {}

    public ClickGuiScreen() {
        super(Text.literal("Aurora"));
        List<Category> cats = mm.usedCategories();
        selected = cats.get(0);
        if (cfg.rememberCategory.on()) for (Category c : cats) if (c.name().equals(cfg.lastCategory)) selected = c;
        Profiles p = mm.get(Profiles.class);
        if (p != null) p.refresh();
    }

    @Override public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // drawn in render() so it can fade with the open animation (and to skip vanilla blur)
    }

    // ------------------------------------------------------------------ helpers

    private int c(int color) { return ColorUtil.fade(color, alphaMul); }
    private double tx(double x) { return (x - width / 2.0) / scale + width / 2.0; }
    private double ty(double y) { return (y - height / 2.0) / scale + height / 2.0; }

    private void region(int x, int y, int w, int h, IntConsumer action) { region(x, y, w, h, false, action); }

    private void region(int x, int y, int w, int h, boolean overlay, IntConsumer action) {
        int x1 = x, y1 = y, x2 = x + w, y2 = y + h;
        if (!overlay && !clips.isEmpty()) {
            int[] cl = clips.peek();
            x1 = Math.max(x1, cl[0]); y1 = Math.max(y1, cl[1]);
            x2 = Math.min(x2, cl[2]); y2 = Math.min(y2, cl[3]);
            if (x2 <= x1 || y2 <= y1) return;
        }
        regions.add(new Region(x1, y1, x2 - x1, y2 - y1, overlay, action));
    }

    private void pushClip(DrawContext ctx, int x1, int y1, int x2, int y2) {
        if (!clips.isEmpty()) {
            int[] p = clips.peek();
            x1 = Math.max(x1, p[0]); y1 = Math.max(y1, p[1]);
            x2 = Math.min(x2, p[2]); y2 = Math.min(y2, p[3]);
        }
        clips.push(new int[]{x1, y1, Math.max(x1, x2), Math.max(y1, y2)});
        ctx.enableScissor(x1, y1, Math.max(x1, x2), Math.max(y1, y2));
    }

    private void popClip(DrawContext ctx) {
        clips.pop();
        ctx.disableScissor();
    }

    private boolean hover(int x, int y, int w, int h) {
        if (!Render2D.hovered(mouseX, mouseY, x, y, w, h)) return false;
        if (clips.isEmpty()) return true;
        int[] cl = clips.peek();
        return mouseX >= cl[0] && mouseY >= cl[1] && mouseX < cl[2] && mouseY < cl[3];
    }

    private float anim(Map<Module, Float> map, Module m, float target, float speed) {
        float v = map.getOrDefault(m, target);
        v = Anim.approach(v, target, speed * theme.speed(), dt);
        map.put(m, v);
        return v;
    }

    private static String trimToWidth(String s, int w) {
        if (Render2D.width(s) <= w) return s;
        String dots = "...";
        while (!s.isEmpty() && Render2D.width(s + dots) > w) s = s.substring(0, s.length() - 1);
        return s + dots;
    }

    private static String trimFromStart(String s, int w) {
        while (!s.isEmpty() && Render2D.width(s) > w) s = s.substring(1);
        return s;
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        dt = timer.tick();
        if (cfg.openAnimation.on()) open = Anim.approach(open, closing ? 0f : 1f, 11f * theme.speed(), dt);
        else open = closing ? 0f : 1f;
        if (closing && open < 0.04f) { finishClose(); return; }
        float e = Anim.easeOutCubic(open);
        alphaMul = e;

        if (cfg.blurBackground.on()) ctx.fill(0, 0, width, height, ColorUtil.withAlpha(0x05060A, Math.round(120 * e)));

        float gs = cfg.guiScale.f();
        float fit = Math.min(1f, Math.min((width - 16f) / (W * gs), (height - 16f) / (H * gs)));
        scale = gs * fit * (0.94f + 0.06f * Anim.easeOutBack(open));
        mouseX = tx(mx);
        mouseY = ty(my);

        if (drag != null) {
            double f = (mouseX - drag.x()) / Math.max(1, drag.w());
            drag.onFraction().accept(Math.max(0, Math.min(1, f)));
        }

        regions.clear();
        clips.clear();

        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(width / 2f, height / 2f);
        m.scale(scale, scale);
        m.translate(-width / 2f, -height / 2f);

        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        Render2D.roundRect(ctx, x0, y0, W, H, 10, c(theme.background()));
        Render2D.roundRect(ctx, x0, y0, SIDEBAR, H, 10, c(theme.panel()));
        Render2D.rect(ctx, x0 + SIDEBAR - 10, y0, 10, H, c(theme.panel()));

        drawSidebar(ctx, x0, y0);
        drawHeader(ctx, x0, y0);
        drawModuleList(ctx, x0, y0);
        drawDropdown(ctx);

        m.popMatrix();
    }

    private void drawSidebar(DrawContext ctx, int x0, int y0) {
        Render2D.styledText(ctx, "Aurora", x0 + 14, y0 + 13, "Wave", theme.accent(), theme.accent2(), false, alphaMul);
        Render2D.text(ctx, "visual client", x0 + 14, y0 + 24, c(theme.subtext()), false);

        List<Category> cats = mm.usedCategories();
        int cy = y0 + 46;
        int targetY = cy;
        for (int i = 0; i < cats.size(); i++) if (cats.get(i) == selected && search.isBlank()) targetY = cy + i * 22;
        catBarY = catBarY < 0 ? targetY : Anim.approach(catBarY, targetY, 16f * theme.speed(), dt);
        if (search.isBlank()) {
            Render2D.roundRect(ctx, x0 + 8, Math.round(catBarY), SIDEBAR - 16, 19, 5, c(ColorUtil.fade(theme.accent(), 0.16f)));
            Render2D.roundRect(ctx, x0 + 8, Math.round(catBarY) + 5, 2, 9, 1, c(theme.accent()));
        }
        for (Category cat : cats) {
            boolean sel = cat == selected && search.isBlank();
            boolean hov = hover(x0 + 8, cy, SIDEBAR - 16, 19);
            int col = sel ? theme.text() : hov ? ColorUtil.lerp(theme.subtext(), theme.text(), 0.6f) : theme.subtext();
            Render2D.text(ctx, cat.icon, x0 + 16, cy + 6, c(sel ? theme.accent() : col), false);
            Render2D.text(ctx, cat.display, x0 + 30, cy + 6, c(col), false);
            final Category target = cat;
            region(x0 + 8, cy, SIDEBAR - 16, 19, b -> {
                selected = target;
                cfg.lastCategory = target.name();
                search = "";
                searchFocused = false;
                scrollTarget = 0;
                scroll = 0;
            });
            cy += 22;
        }

        int by = y0 + H - 50;
        boolean hov = hover(x0 + 10, by, SIDEBAR - 20, 18);
        Render2D.roundRect(ctx, x0 + 10, by, SIDEBAR - 20, 18, 5, c(hov ? ColorUtil.fade(theme.accent(), 0.35f) : theme.card()));
        Render2D.centeredText(ctx, "Edit HUD Layout", x0 + SIDEBAR / 2, by + 5, c(theme.text()), false);
        region(x0 + 10, by, SIDEBAR - 20, 18, b -> client.setScreen(new HudEditorScreen(this)));

        Render2D.text(ctx, trimToWidth("Profile: " + AuroraClient.config().active(), SIDEBAR - 24), x0 + 12, y0 + H - 22, c(theme.subtext()), false);
    }

    private void drawHeader(DrawContext ctx, int x0, int y0) {
        int lx = x0 + SIDEBAR + 12;
        String title = search.isBlank() ? selected.display : "Search";
        Render2D.text(ctx, title, lx, y0 + 14, c(theme.text()), false);

        int sw = 140, sh = 16, sx = x0 + W - 12 - sw, sy = y0 + 10;
        boolean hov = hover(sx, sy, sw, sh);
        Render2D.roundRect(ctx, sx, sy, sw, sh, 5, c(searchFocused ? ColorUtil.lerp(theme.card(), theme.accent(), 0.12f) : hov ? ColorUtil.brighten(theme.card(), 0.04f) : theme.card()));
        String shown = search.isEmpty() && !searchFocused ? "Search modules..." : trimFromStart(search, sw - 24) + caret(searchFocused);
        Render2D.text(ctx, "⌕", sx + 5, sy + 4, c(theme.subtext()), false);
        Render2D.text(ctx, shown, sx + 16, sy + 4, c(search.isEmpty() && !searchFocused ? theme.subtext() : theme.text()), false);
        region(sx, sy, sw, sh, b -> {
            if (b == 1) search = "";
            searchFocused = true;
        });
    }

    private static String caret(boolean focused) {
        return focused && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "";
    }

    private void drawModuleList(DrawContext ctx, int x0, int y0) {
        int lx = x0 + SIDEBAR + 10, ly = y0 + 34, lw = W - SIDEBAR - 20, lh = H - 42;
        List<Module> list = search.isBlank() ? mm.byCategory(selected) : mm.search(search);

        pushClip(ctx, lx - 2, ly, lx + lw + 2, ly + lh);
        int y = ly + 2 - Math.round(scroll);
        if (list.isEmpty()) Render2D.centeredText(ctx, "No modules match \"" + search + "\"", lx + lw / 2, ly + 30, c(theme.subtext()), false);
        for (Module mod : list) y += drawModule(ctx, mod, lx, y, lw) + 6;
        popClip(ctx);

        int total = y + Math.round(scroll) - ly;
        float max = Math.max(0, total - lh);
        scrollTarget = Math.max(0, Math.min(max, scrollTarget));
        scroll = Anim.approach(scroll, scrollTarget, 18f, dt);
        if (max > 0) {
            int barH = Math.max(20, Math.round(lh * (lh / (float) total)));
            int barY = ly + Math.round((lh - barH) * (scroll / max));
            Render2D.roundRect(ctx, x0 + W - 6, barY, 3, barH, 1, c(ColorUtil.fade(theme.subtext(), 0.5f)));
        }
    }

    private int drawModule(DrawContext ctx, Module mod, int x, int y, int w) {
        float ta = anim(toggleAnim, mod, mod.isEnabled() ? 1f : 0f, 14f);
        float ea = anim(expandAnim, mod, expanded.contains(mod) ? 1f : 0f, 13f);
        int settingsH = settingsHeight(mod);
        int h = HEADER + Math.round(settingsH * Anim.easeOutCubic(ea));

        boolean hov = hover(x, y, w, HEADER);
        int bg = hov ? ColorUtil.brighten(theme.card(), 0.035f) : theme.card();
        Render2D.roundRect(ctx, x, y, w, h, 6, c(bg));
        if (mod.isToggleable() && ta > 0.01f) Render2D.roundRect(ctx, x, y + 9, 2, HEADER - 18, 1, c(ColorUtil.fade(theme.accent(), ta)));

        int nameCol = mod.isToggleable() ? ColorUtil.lerp(ColorUtil.lerp(theme.subtext(), theme.text(), 0.55f), theme.text(), ta) : theme.text();
        Render2D.text(ctx, mod.getName(), x + 10, y + 7, c(nameCol), false);
        Render2D.text(ctx, trimToWidth(mod.getDescription(), w - 80), x + 10, y + 19, c(theme.subtext()), false);

        boolean hasSettings = settingsH > 0;
        int right = x + w - 10;
        if (hasSettings) {
            String chev = expanded.contains(mod) ? "▾" : "▸";
            Render2D.text(ctx, chev, right - 6, y + 12, c(theme.subtext()), false);
            right -= 14;
        }
        if (mod.isToggleable()) drawSwitch(ctx, right - 22, y + 11, ta);

        region(x, y, w, HEADER, b -> {
            if (b == 0 && mod.isToggleable()) mod.toggle();
            else if (hasSettings) { if (!expanded.remove(mod)) expanded.add(mod); }
        });
        if (hasSettings) region(x + w - 22, y, 22, HEADER, b -> { if (!expanded.remove(mod)) expanded.add(mod); });

        if (ea > 0.01f) {
            pushClip(ctx, x, y + HEADER, x + w, y + h);
            Render2D.rect(ctx, x + 10, y + HEADER - 1, w - 20, 1, c(ColorUtil.fade(theme.subtext(), 0.15f)));
            int sy = y + HEADER + 4;
            for (Setting<?> s : mod.getSettings()) {
                if (s.isHidden() || !s.isVisible()) continue;
                sy += drawSetting(ctx, s, x + 10, sy, w - 20);
            }
            popClip(ctx);
        }
        return h;
    }

    private int settingsHeight(Module mod) {
        int h = 0;
        for (Setting<?> s : mod.getSettings()) if (!s.isHidden() && s.isVisible()) h += rowHeight(s);
        return h == 0 ? 0 : h + 8;
    }

    private int rowHeight(Setting<?> s) {
        if (s instanceof Settings.Bool) return 16;
        if (s instanceof Settings.Number) return 24;
        if (s instanceof Settings.Mode) return 18;
        if (s instanceof Settings.Color col) {
            if (col != colorOpen) return 18;
            return 18 + (col.allowAlpha ? 4 : 3) * 13 + (col.allowRainbow ? 16 : 0) + 4;
        }
        if (s instanceof Settings.Text) return 20;
        if (s instanceof Settings.Key) return 18;
        if (s instanceof Settings.Action) return 21;
        if (s instanceof Settings.Label) return 14;
        return 0;
    }

    private void drawSwitch(DrawContext ctx, int x, int y, float t) {
        int track = ColorUtil.lerp(ColorUtil.brighten(theme.panel(), 0.08f), theme.accent(), t);
        Render2D.roundRect(ctx, x, y, 22, 11, 5, c(track));
        int kx = x + 5 + Math.round(11 * t);
        Render2D.circle(ctx, kx, y + 5, 3, c(0xFFFFFFFF));
    }

    private int drawSetting(DrawContext ctx, Setting<?> s, int x, int y, int w) {
        int h = rowHeight(s);
        int text = theme.text(), sub = theme.subtext();

        if (s instanceof Settings.Bool b) {
            Render2D.text(ctx, b.getName(), x, y + 4, c(text), false);
            drawSwitch(ctx, x + w - 22, y + 2, b.on() ? 1f : 0f);
            region(x, y, w, h, btn -> b.toggle());

        } else if (s instanceof Settings.Number n) {
            Render2D.text(ctx, n.getName(), x, y + 2, c(text), false);
            String v = n.display();
            Render2D.text(ctx, v, x + w - Render2D.width(v), y + 2, c(sub), false);
            int ty = y + 15;
            Render2D.roundRect(ctx, x, ty, w, 4, 2, c(ColorUtil.brighten(theme.panel(), 0.06f)));
            int fw = Math.round((float) (w * n.fraction()));
            Render2D.roundRect(ctx, x, ty, Math.max(4, fw), 4, 2, c(theme.accent()));
            Render2D.circle(ctx, x + fw, ty + 2, 4, c(0xFFFFFFFF));
            region(x - 4, y, w + 8, h, btn -> {
                if (btn == 1) { n.reset(); return; }
                drag = new Drag(x, w, n::setFraction);
            });

        } else if (s instanceof Settings.Mode md) {
            Render2D.text(ctx, md.getName(), x, y + 5, c(text), false);
            int bw = 70;
            for (String o : md.modes()) bw = Math.max(bw, Render2D.width(o) + 22);
            bw = Math.min(bw, w / 2);
            int bx = x + w - bw;
            boolean open = dropdown == md;
            Render2D.roundRect(ctx, bx, y + 1, bw, 15, 4, c(open ? ColorUtil.lerp(theme.panel(), theme.accent(), 0.2f) : ColorUtil.brighten(theme.panel(), 0.05f)));
            Render2D.text(ctx, trimToWidth(md.get(), bw - 18), bx + 6, y + 5, c(text), false);
            Render2D.text(ctx, open ? "▴" : "▾", bx + bw - 10, y + 5, c(sub), false);
            final int fbw = bw;
            region(bx, y + 1, bw, 15, btn -> {
                if (btn == 1) { // right click cycles backwards quickly
                    List<String> ms = md.modes();
                    int i = ms.indexOf(md.get());
                    md.set(ms.get((i - 1 + ms.size()) % ms.size()));
                    return;
                }
                dropdown = md;
                ddX = bx; ddY = y + 17; ddW = fbw;
            });

        } else if (s instanceof Settings.Color col) {
            Render2D.text(ctx, col.getName(), x, y + 5, c(text), false);
            int sx = x + w - 24;
            Render2D.roundRect(ctx, sx - 1, y + 3, 24, 12, 3, c(0xFF000000 | 0x2A2A2A));
            Render2D.roundRect(ctx, sx, y + 4, 22, 10, 3, c(ColorUtil.withAlpha(col.color(), Math.max(60, ColorUtil.alpha(col.color())))));
            if (col.rainbow) Render2D.text(ctx, "✨", sx - 12, y + 5, c(sub), false);
            region(x, y, w, 18, btn -> {
                if (colorOpen == col) { colorOpen = null; return; }
                colorOpen = col;
                float[] v = ColorUtil.toHsb(col.get());
                hsb[0] = v[0]; hsb[1] = v[1]; hsb[2] = v[2];
                editAlpha = ColorUtil.alpha(col.get());
            });
            if (colorOpen == col) drawColorPicker(ctx, col, x, y + 18, w);

        } else if (s instanceof Settings.Text t) {
            Render2D.text(ctx, t.getName(), x, y + 6, c(text), false);
            int fw = Math.min(170, (int) (w * 0.62f));
            int fx = x + w - fw;
            boolean focused = focusedText == t;
            Render2D.roundRect(ctx, fx, y + 2, fw, 15, 4, c(focused ? ColorUtil.lerp(theme.panel(), theme.accent(), 0.18f) : ColorUtil.brighten(theme.panel(), 0.05f)));
            String shown = t.get().isEmpty() && !focused ? "click to type" : trimFromStart(t.get(), fw - 14) + caret(focused);
            Render2D.text(ctx, shown, fx + 5, y + 6, c(t.get().isEmpty() && !focused ? sub : text), false);
            region(fx, y + 2, fw, 15, btn -> {
                if (btn == 1) t.set("");
                focusedText = t;
            });

        } else if (s instanceof Settings.Key k) {
            Render2D.text(ctx, k.getName(), x, y + 5, c(text), false);
            String label = binding == k ? "press a key..." : KeyNames.name(k.get());
            int bw = Math.max(40, Render2D.width(label) + 12);
            int bx = x + w - bw;
            Render2D.roundRect(ctx, bx, y + 1, bw, 15, 4, c(binding == k ? ColorUtil.lerp(theme.panel(), theme.accent(), 0.3f) : ColorUtil.brighten(theme.panel(), 0.05f)));
            Render2D.centeredText(ctx, label, bx + bw / 2, y + 5, c(text), false);
            region(bx, y + 1, bw, 15, btn -> {
                if (btn == 1) { k.set(-1); binding = null; return; }
                binding = k;
            });

        } else if (s instanceof Settings.Action a) {
            boolean hov = hover(x, y + 2, w, 16);
            Render2D.roundRect(ctx, x, y + 2, w, 16, 5, c(hov ? ColorUtil.fade(theme.accent(), 0.45f) : ColorUtil.fade(theme.accent(), 0.2f)));
            Render2D.centeredText(ctx, a.getName(), x + w / 2, y + 6, c(text), false);
            region(x, y + 2, w, 16, btn -> a.run());

        } else if (s instanceof Settings.Label l) {
            Render2D.text(ctx, l.getName(), x, y + 3, c(sub), false);
            String v = trimToWidth(l.text(), w - Render2D.width(l.getName()) - 12);
            Render2D.text(ctx, v, x + w - Render2D.width(v), y + 3, c(text), false);
        }
        return h;
    }

    private void drawColorPicker(DrawContext ctx, Settings.Color col, int x, int y, int w) {
        int barX = x + 14, barW = w - 14;
        Runnable apply = () -> col.set(ColorUtil.withAlpha(ColorUtil.hsb(hsb[0], hsb[1], hsb[2]), col.allowAlpha ? editAlpha : 255));

        String[] labels = col.allowAlpha ? new String[]{"H", "S", "B", "A"} : new String[]{"H", "S", "B"};
        for (int row = 0; row < labels.length; row++) {
            int ry = y + 2 + row * 13;
            Render2D.text(ctx, labels[row], x, ry + 1, c(theme.subtext()), false);
            int by = ry + 2;
            float value;
            switch (row) {
                case 0 -> {
                    for (int i = 0; i < barW; i += 2) Render2D.rect(ctx, barX + i, by, 2, 6, c(ColorUtil.hsb(i / (float) barW, 1f, 1f)));
                    value = hsb[0];
                }
                case 1 -> {
                    Render2D.hGradient(ctx, barX, by, barW, 6, c(ColorUtil.hsb(hsb[0], 0f, hsb[2])), c(ColorUtil.hsb(hsb[0], 1f, hsb[2])));
                    value = hsb[1];
                }
                case 2 -> {
                    Render2D.hGradient(ctx, barX, by, barW, 6, c(0xFF000000), c(ColorUtil.hsb(hsb[0], hsb[1], 1f)));
                    value = hsb[2];
                }
                default -> {
                    Render2D.rect(ctx, barX, by, barW, 6, c(0xFF2A2A2A));
                    int base = ColorUtil.hsb(hsb[0], hsb[1], hsb[2]);
                    Render2D.hGradient(ctx, barX, by, barW, 6, c(ColorUtil.withAlpha(base, 0)), c(base));
                    value = editAlpha / 255f;
                }
            }
            int kx = barX + Math.round(value * barW);
            Render2D.rect(ctx, kx - 1, by - 2, 3, 10, c(0xFFFFFFFF));
            final int r = row;
            region(barX - 3, ry, barW + 6, 12, btn -> drag = new Drag(barX, barW, f -> {
                switch (r) {
                    case 0 -> hsb[0] = (float) Math.min(0.999, f);
                    case 1 -> hsb[1] = (float) f;
                    case 2 -> hsb[2] = (float) f;
                    default -> editAlpha = (int) Math.round(f * 255);
                }
                apply.run();
            }));
        }
        if (col.allowRainbow) {
            int ry = y + 2 + labels.length * 13 + 1;
            Render2D.text(ctx, "Rainbow", x, ry + 3, c(theme.text()), false);
            drawSwitch(ctx, x + w - 22, ry + 1, col.rainbow ? 1f : 0f);
            region(x, ry, w, 14, btn -> col.setRainbow(!col.rainbow));
        }
    }

    private void drawDropdown(DrawContext ctx) {
        if (dropdown == null) return;
        List<String> modes = dropdown.modes();
        int rowH = 14;
        int h = modes.size() * rowH + 4;
        Render2D.roundRect(ctx, ddX, ddY, ddW, h, 5, c(ColorUtil.brighten(theme.panel(), 0.03f)));
        int y = ddY + 2;
        for (String mode : modes) {
            boolean hov = Render2D.hovered(mouseX, mouseY, ddX, y, ddW, rowH);
            boolean sel = mode.equals(dropdown.get());
            if (hov) Render2D.roundRect(ctx, ddX + 2, y, ddW - 4, rowH, 3, c(ColorUtil.fade(theme.accent(), 0.25f)));
            Render2D.text(ctx, mode, ddX + 6, y + 3, c(sel ? theme.accent() : theme.text()), false);
            final Settings.Mode target = dropdown;
            region(ddX, y, ddW, rowH, true, b -> target.set(mode));
            y += rowH;
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = tx(click.x()), my = ty(click.y());
        int button = click.button();
        if (closing) return true;

        if (dropdown != null) {
            for (int i = regions.size() - 1; i >= 0; i--) {
                Region r = regions.get(i);
                if (r.overlay() && Render2D.hovered(mx, my, r.x(), r.y(), r.w(), r.h())) {
                    r.action().accept(button);
                    break;
                }
            }
            dropdown = null;
            return true;
        }

        focusedText = null;
        searchFocused = false;
        binding = null;
        for (int i = regions.size() - 1; i >= 0; i--) {
            Region r = regions.get(i);
            if (!r.overlay() && Render2D.hovered(mx, my, r.x(), r.y(), r.w(), r.h())) {
                r.action().accept(button);
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        drag = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (dropdown != null) return true;
        scrollTarget -= (float) (verticalAmount * 26);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (binding != null) {
            binding.set(key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE ? -1 : key);
            binding = null;
            return true;
        }
        if (focusedText != null || searchFocused) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                focusedText = null;
                searchFocused = false;
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                String v = current();
                if (!v.isEmpty()) setCurrent((input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0 ? "" : v.substring(0, v.length() - 1));
                return true;
            }
            if (key == GLFW.GLFW_KEY_V && (input.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0) {
                String clip = client.keyboard.getClipboard();
                if (clip != null) setCurrent(current() + clip.replaceAll("[\\r\\n\\t]", "").trim());
                return true;
            }
            return true;
        }
        if (dropdown != null && key == GLFW.GLFW_KEY_ESCAPE) { dropdown = null; return true; }
        if (key == GLFW.GLFW_KEY_ESCAPE || key == cfg.openKey.get()) { close(); return true; }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (focusedText == null && !searchFocused) return false;
        int cp = input.codepoint();
        if (cp < 32 || cp == 127) return true;
        String add = new String(Character.toChars(cp));
        setCurrent(current() + add);
        return true;
    }

    private String current() { return focusedText != null ? focusedText.get() : search; }

    private void setCurrent(String v) {
        if (focusedText != null) {
            if (v.length() > focusedText.maxLength) v = v.substring(0, focusedText.maxLength);
            focusedText.set(v);
        } else {
            search = v.length() > 32 ? v.substring(0, 32) : v;
            scrollTarget = 0;
        }
    }

    @Override
    public void close() {
        if (cfg.openAnimation.on()) closing = true;
        else finishClose();
    }

    private void finishClose() {
        AuroraClient.config().saveActive();
        if (client != null) client.setScreen(null);
    }
}
