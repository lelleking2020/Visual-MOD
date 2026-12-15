package dev.aurora.client.modules.animations;

import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.setting.Settings;

/** Changes how long the arm swing animation lasts. Purely cosmetic: attack timing is unaffected. */
public class SlowSwing extends Module {
    public final Settings.Mode mode = add(new Settings.Mode("Mode", "Multiplier", "Multiplier", "Fixed"));
    public final Settings.Number multiplier = add(new Settings.Number("Swing Duration", 2.0, 0.25, 5.0, 0.05, "x"), () -> mode.is("Multiplier"));
    public final Settings.Number fixedTicks = add(new Settings.Number("Swing Ticks", 12, 2, 40, 1, "t"), () -> mode.is("Fixed"));
    public final Settings.Bool otherPlayers = add(new Settings.Bool("Apply To Other Players", false));

    public SlowSwing() {
        super("Slow Swing", "Customise the hand swing speed", Category.ANIMATIONS);
    }

    public int modify(int vanilla) {
        if (mode.is("Fixed")) return fixedTicks.i();
        return Math.max(1, Math.round(vanilla * multiplier.f()));
    }
}
