package dev.aurora.client.modules.hud;

import dev.aurora.client.module.HudModule;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.ColorUtil;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffectInstance;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class PotionHud extends HudModule {
    public final Settings.Mode sort = add(new Settings.Mode("Sort", "Duration", "Duration", "Name", "None"));
    public final Settings.Bool effectColors = add(new Settings.Bool("Effect Colours", true));
    public final Settings.Bool showLevel = add(new Settings.Bool("Show Level", true));
    public final Settings.Bool blinkEnding = add(new Settings.Bool("Blink When Ending", true));
    public final Settings.Bool rightAlign = add(new Settings.Bool("Right Align Time", true));

    private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    private record Line(String name, String time, int color, boolean ending) {}

    public PotionHud() {
        super("Potion HUD", "Active effects with timers", 0.005, 0.5, false);
    }

    private static boolean editorOpen() { return MinecraftClient.getInstance().currentScreen instanceof dev.aurora.client.gui.HudEditorScreen; }

    private List<Line> lines(boolean editor) {
        List<Line> out = new ArrayList<>();
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p != null) {
            List<StatusEffectInstance> effects = new ArrayList<>(p.getStatusEffects());
            if (sort.is("Duration")) effects.sort(Comparator.comparingInt(StatusEffectInstance::getDuration).reversed());
            else if (sort.is("Name")) effects.sort(Comparator.comparing(e -> e.getEffectType().value().getName().getString()));
            for (StatusEffectInstance e : effects) {
                String name = e.getEffectType().value().getName().getString();
                int amp = e.getAmplifier() + 1;
                if (showLevel.on() && amp > 1) name += " " + (amp < ROMAN.length ? ROMAN[amp] : String.valueOf(amp));
                String time;
                boolean ending = false;
                if (e.isInfinite()) time = "∞";
                else {
                    int secs = e.getDuration() / 20;
                    time = String.format("%d:%02d", secs / 60, secs % 60);
                    ending = secs <= 10;
                }
                out.add(new Line(name, time, 0xFF000000 | e.getEffectType().value().getColor(), ending));
            }
        }
        if (out.isEmpty() && editor) {
            out.add(new Line("Speed II", "1:30", 0xFF33EBFF, false));
            out.add(new Line("Night Vision", "4:12", 0xFFC2FF66, false));
        }
        return out;
    }

    @Override
    public int width() {
        int w = 70;
        for (Line l : lines(editorOpen())) w = Math.max(w, Render2D.width(l.name()) + Render2D.width(l.time()) + 28);
        return w;
    }

    @Override public int height() { return Math.max(1, lines(editorOpen()).size()) * 11 + 5; }

    @Override
    public void draw(DrawContext ctx, float tickDelta, boolean editor) {
        List<Line> ls = lines(editor);
        if (ls.isEmpty()) return;
        int w = width();
        drawBackground(ctx, w, ls.size() * 11 + 5);
        int y = 4;
        boolean blinkOff = (System.currentTimeMillis() / 400) % 2 == 0;
        for (Line l : ls) {
            int dot = effectColors.on() ? l.color() : accent();
            Render2D.circle(ctx, 7, y + 3, 2, dot);
            label(ctx, l.name(), 13, y, effectColors.on() ? ColorUtil.lerp(text(), l.color(), 0.35f) : text());
            int tc = l.ending() && blinkEnding.on() && blinkOff ? 0xFFFF6B6B : mute(text());
            int tx = rightAlign.on() ? w - 5 - Render2D.width(l.time()) : 17 + Render2D.width(l.name());
            label(ctx, l.time(), tx, y, tc);
            y += 11;
        }
    }
}
