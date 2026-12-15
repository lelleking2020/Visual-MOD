package dev.aurora.client.modules.hud;

import dev.aurora.client.module.HudModule;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.spotify.SpotifyService;
import dev.aurora.client.util.Anim;
import dev.aurora.client.util.ColorUtil;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;

/**
 * Now-playing widget. The visualizer is an animation driven by play/pause state:
 * Spotify's Web API does not expose live audio data (its audio-analysis endpoint is closed to new apps).
 */
public class SpotifyHud extends HudModule {
    public final Settings.Mode mode = add(new Settings.Mode("Mode", "Expanded", "Minimal", "Expanded"));
    public final Settings.Bool cover = add(new Settings.Bool("Album Cover", true));
    public final Settings.Bool progress = add(new Settings.Bool("Progress Bar", true));
    public final Settings.Bool times = add(new Settings.Bool("Time Labels", true), () -> mode.is("Expanded") && progress.on());
    public final Settings.Bool visualizer = add(new Settings.Bool("Visualizer", true));
    public final Settings.Number bars = add(new Settings.Number("Visualizer Bars", 14, 6, 32, 1), visualizer::on);
    public final Settings.Mode visualizerStyle = add(new Settings.Mode("Visualizer Style", "Bars", "Bars", "Mirrored", "Dots"), visualizer::on);
    public final Settings.Bool useTheme = add(new Settings.Bool("Use Theme Colours", true));
    public final Settings.Color barColor = add(new Settings.Color("Accent Colour", 0xFF1DB954), () -> !useTheme.on());
    public final Settings.Color barColor2 = add(new Settings.Color("Accent Colour 2", 0xFF1ED7B5), () -> !useTheme.on());
    public final Settings.Bool hideWhenIdle = add(new Settings.Bool("Hide When Nothing Plays", true));
    public final Settings.Number widthSetting = add(new Settings.Number("Width", 170, 120, 260, 2, "px"));

    private final Anim.Timer timer = new Anim.Timer();
    private float playAnim, visible;
    private float[] barHeights = new float[0];
    private long marqueeStart = System.currentTimeMillis();
    private String lastTitle = "";

    public SpotifyHud() {
        super("Spotify", "Now playing from your Spotify account", 0.99, 0.97, false);
    }

    private boolean expanded() { return mode.is("Expanded"); }
    @Override public int width() { return widthSetting.i(); }
    @Override public int height() { return expanded() ? 50 : 22; }

    private int a1() { return useTheme.on() ? accent() : barColor.color(); }
    private int a2() { return useTheme.on() ? accent2() : barColor2.color(600); }

    @Override
    public void draw(DrawContext ctx, float tickDelta, boolean editor) {
        float dt = timer.tick();
        SpotifyService sp = SpotifyService.get();
        SpotifyService.Track t = sp.track();
        if (t == null && editor) {
            t = new SpotifyService.Track(sp.connected() ? "Nothing playing" : "Spotify not connected",
                    sp.connected() ? "Start a song on any device" : "Settings › Spotify Account", "", 200_000, 72_000,
                    System.currentTimeMillis(), false, null);
        }
        boolean show = t != null || !hideWhenIdle.on();
        visible = Anim.approach(visible, show ? 1f : 0f, 10f, dt);
        if (visible < 0.02f) return;
        if (t == null) t = new SpotifyService.Track("Nothing playing", "", "", 1, 0, System.currentTimeMillis(), false, null);

        playAnim = Anim.approach(playAnim, t.playing() ? 1f : 0f, 6f, dt);
        if (!t.title().equals(lastTitle)) { lastTitle = t.title(); marqueeStart = System.currentTimeMillis(); }

        int w = width(), h = height();
        if (background.on()) Render2D.roundRect(ctx, 0, 0, w, h, cornerRadius.i(), ColorUtil.fade(backgroundColor.color(), visible));

        int coverSize = expanded() ? h - 10 : h - 6;
        int tx = 5;
        if (cover.on()) {
            int cx = expanded() ? 5 : 3, cy = expanded() ? 5 : 3;
            if (sp.coverReady() && t.coverUrl() != null) {
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, SpotifyService.COVER_ID, cx, cy, 0f, 0f, coverSize, coverSize, 64, 64, 64, 64);
            } else {
                Render2D.roundRect(ctx, cx, cy, coverSize, coverSize, 3, ColorUtil.fade(a1(), 0.25f * visible));
                Render2D.centeredText(ctx, "♫", cx + coverSize / 2, cy + coverSize / 2 - 4, ColorUtil.fade(text(), visible), false);
            }
            tx = cx + coverSize + 6;
        }
        int textW = w - tx - 6;

        if (expanded()) {
            String status = t.playing() ? "▶" : "❙❙";
            int statusW = Render2D.width(status);
            marquee(ctx, t.title(), tx, 6, textW - statusW - 4, ColorUtil.fade(text(), visible));
            label(ctx, status, w - 6 - statusW, 6, ColorUtil.fade(a1(), visible));
            String artist = t.artist();
            while (!artist.isEmpty() && Render2D.width(artist) > textW) artist = artist.substring(0, artist.length() - 1);
            label(ctx, artist, tx, 17, ColorUtil.fade(mute(text()), visible));

            if (visualizer.on()) drawVisualizer(ctx, tx, 28, textW, 9, dt);
            if (progress.on()) drawProgress(ctx, t, tx, 41, textW);
        } else {
            int vw = visualizer.on() ? 22 : 0;
            marquee(ctx, t.title() + (t.artist().isEmpty() ? "" : " • " + t.artist()), tx, 5, textW - vw - (vw > 0 ? 4 : 0), ColorUtil.fade(text(), visible));
            if (visualizer.on()) drawVisualizer(ctx, w - 6 - vw, 4, vw, 9, dt);
            if (progress.on()) {
                float p = t.durationMs() > 0 ? t.progressNow() / (float) t.durationMs() : 0;
                Render2D.rect(ctx, tx, h - 5, textW, 2, ColorUtil.fade(text(), 0.15f * visible));
                Render2D.hGradient(ctx, tx, h - 5, Math.round(textW * p), 2, ColorUtil.fade(a1(), visible), ColorUtil.fade(a2(), visible));
            }
        }
    }

    private void drawProgress(DrawContext ctx, SpotifyService.Track t, int x, int y, int w) {
        float p = t.durationMs() > 0 ? t.progressNow() / (float) t.durationMs() : 0;
        int barX = x, barW = w;
        if (times.on()) {
            String a = fmt(t.progressNow()), b = fmt(t.durationMs());
            int aw = Render2D.width(a), bw = Render2D.width(b);
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(x, y - 1);
            ctx.getMatrices().scale(0.75f, 0.75f);
            Render2D.text(ctx, a, 0, 0, ColorUtil.fade(mute(text()), visible), false);
            Render2D.text(ctx, b, Math.round(w / 0.75f) - bw, 0, ColorUtil.fade(mute(text()), visible), false);
            ctx.getMatrices().popMatrix();
            barX = x + Math.round(aw * 0.75f) + 4;
            barW = w - Math.round((aw + bw) * 0.75f) - 8;
        }
        Render2D.roundRect(ctx, barX, y + 1, barW, 3, 1, ColorUtil.fade(text(), 0.15f * visible));
        int fw = Math.round(barW * Math.max(0, Math.min(1, p)));
        Render2D.hGradient(ctx, barX, y + 1, fw, 3, ColorUtil.fade(a1(), visible), ColorUtil.fade(a2(), visible));
        Render2D.circle(ctx, barX + fw, y + 2, 2, ColorUtil.fade(0xFFFFFFFF, visible));
    }

    private void drawVisualizer(DrawContext ctx, int x, int y, int w, int h, float dt) {
        int n = bars.i();
        if (barHeights.length != n) barHeights = new float[n];
        int gap = 1;
        int bw = Math.max(1, (w - (n - 1) * gap) / n);
        double time = System.currentTimeMillis() / 1000.0;
        String style = visualizerStyle.get();
        for (int i = 0; i < n; i++) {
            double target = 0.15 + 0.85 * playAnim * Math.abs(
                    0.55 * Math.sin(time * 6.1 + i * 0.9) * Math.sin(time * 1.7 + i * 0.35)
                    + 0.45 * Math.sin(time * 9.3 + i * 2.1 + Math.sin(time + i)));
            barHeights[i] = Anim.approach(barHeights[i], (float) target, 18f, dt);
            int bh = Math.max(1, Math.round(h * barHeights[i]));
            int col = ColorUtil.fade(ColorUtil.lerp(a1(), a2(), i / (float) Math.max(1, n - 1)), visible);
            int bx = x + i * (bw + gap);
            switch (style) {
                case "Mirrored" -> Render2D.rect(ctx, bx, y + (h - bh) / 2, bw, Math.max(1, bh), col);
                case "Dots" -> Render2D.rect(ctx, bx, y + h - bh, bw, Math.min(2, bh), col);
                default -> Render2D.rect(ctx, bx, y + h - bh, bw, bh, col);
            }
        }
    }

    private void marquee(DrawContext ctx, String s, int x, int y, int maxW, int color) {
        int sw = Render2D.width(s);
        if (sw <= maxW || maxW <= 0) { label(ctx, s, x, y, color); return; }
        long elapsed = System.currentTimeMillis() - marqueeStart;
        int travel = sw - maxW + 10;
        double cycle = 2000 + travel * 40.0 + 2000;
        double tt = elapsed % (long) (cycle * 2);
        double pos;
        if (tt < 2000) pos = 0;
        else if (tt < cycle - 2000) pos = (tt - 2000) / 40.0;
        else if (tt < cycle) pos = travel;
        else if (tt < cycle * 2 - 2000) pos = travel - (tt - cycle) / 40.0;
        else pos = 0;
        ctx.enableScissor(x, y - 1, x + maxW, y + 10);
        label(ctx, s, x - (int) Math.round(Math.max(0, Math.min(travel, pos))), y, color);
        ctx.disableScissor();
    }

    private static String fmt(long ms) {
        long s = ms / 1000;
        return s / 60 + ":" + String.format("%02d", s % 60);
    }
}
