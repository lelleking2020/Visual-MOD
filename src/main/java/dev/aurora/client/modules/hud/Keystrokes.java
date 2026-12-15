package dev.aurora.client.modules.hud;

import dev.aurora.client.module.HudModule;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.Anim;
import dev.aurora.client.util.ColorUtil;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;

import java.util.HashMap;
import java.util.Map;

/** Purely visual display of which movement/mouse keys are held. */
public class Keystrokes extends HudModule {
    public final Settings.Number keySize = add(new Settings.Number("Key Size", 20, 14, 30, 1, "px"));
    public final Settings.Number gap = add(new Settings.Number("Gap", 2, 0, 6, 1, "px"));
    public final Settings.Bool showMouse = add(new Settings.Bool("Mouse Buttons", true));
    public final Settings.Bool showSpace = add(new Settings.Bool("Space Bar", true));
    public final Settings.Color pressedColor = add(new Settings.Color("Pressed Colour", 0xD0FFFFFF));
    public final Settings.Color pressedText = add(new Settings.Color("Pressed Text", 0xFF101218));
    public final Settings.Bool useAccent = add(new Settings.Bool("Use Theme Accent", true));
    public final Settings.Number fadeSpeed = add(new Settings.Number("Fade Speed", 18, 4, 40, 1));

    private final Map<String, Float> anim = new HashMap<>();
    private final Anim.Timer timer = new Anim.Timer();
    private float dt;

    public Keystrokes() {
        super("Keystrokes", "Animated WASD / mouse key display (visual only)", 0.005, 0.6, false);
        background.set(false);
    }

    @Override public int width() { return keySize.i() * 3 + gap.i() * 2; }

    @Override
    public int height() {
        int k = keySize.i(), g = gap.i();
        int h = k * 2 + g;
        if (showMouse.on()) h += g + k;
        if (showSpace.on()) h += g + Math.max(8, k / 2);
        return h;
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta, boolean editor) {
        dt = timer.tick();
        GameOptions o = MinecraftClient.getInstance().options;
        int k = keySize.i(), g = gap.i();
        int full = width();

        key(ctx, o.forwardKey, k + g, 0, k, k);
        key(ctx, o.leftKey, 0, k + g, k, k);
        key(ctx, o.backKey, k + g, k + g, k, k);
        key(ctx, o.rightKey, (k + g) * 2, k + g, k, k);
        int y = (k + g) * 2;
        if (showMouse.on()) {
            int half = (full - g) / 2;
            box(ctx, "LMB", o.attackKey.isPressed(), 0, y, half, k);
            box(ctx, "RMB", o.useKey.isPressed(), half + g, y, full - half - g, k);
            y += k + g;
        }
        if (showSpace.on()) {
            int sh = Math.max(8, k / 2);
            float a = animate("space", o.jumpKey.isPressed());
            int bg = ColorUtil.lerp(backgroundColor.color(), pressed(), a);
            Render2D.roundRect(ctx, 0, y, full, sh, Math.min(3, cornerRadius.i()), bg);
            int lineCol = ColorUtil.lerp(text(), pressedText.color(), a);
            Render2D.rect(ctx, full / 2 - k / 2, y + sh / 2, k, 1, lineCol);
        }
    }

    private int pressed() { return useAccent.on() ? ColorUtil.withAlpha(accent(), ColorUtil.alpha(pressedColor.color())) : pressedColor.color(); }

    private void key(DrawContext ctx, KeyBinding binding, int x, int y, int w, int h) {
        String label = binding.getBoundKeyLocalizedText().getString();
        if (label.length() > 3) label = label.substring(0, 3);
        box(ctx, label, binding.isPressed(), x, y, w, h);
    }

    private void box(DrawContext ctx, String label, boolean down, int x, int y, int w, int h) {
        float a = animate(label, down);
        int bg = ColorUtil.lerp(backgroundColor.color(), pressed(), a);
        Render2D.roundRect(ctx, x, y, w, h, Math.min(4, cornerRadius.i()), bg);
        int tc = ColorUtil.lerp(text(), pressedText.color(), a);
        Render2D.text(ctx, label, x + (w - Render2D.width(label)) / 2, y + (h - 8) / 2, tc, shadow.on() && a < 0.5f);
    }

    private float animate(String id, boolean down) {
        float v = anim.getOrDefault(id, 0f);
        v = Anim.approach(v, down ? 1f : 0f, fadeSpeed.f(), dt);
        anim.put(id, v);
        return v;
    }
}
