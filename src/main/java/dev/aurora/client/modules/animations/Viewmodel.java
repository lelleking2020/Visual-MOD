package dev.aurora.client.modules.animations;

import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.setting.Settings;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/** First-person hand position, rotation and scale editor, separately for each hand. */
public class Viewmodel extends Module {
    public final Settings.Mode editing = add(new Settings.Mode("Editing", "Main Hand", "Main Hand", "Off Hand"));
    public final Settings.Bool linkHands = add(new Settings.Bool("Mirror Main To Off Hand", true));

    private final HandSettings main = new HandSettings("", () -> editing.is("Main Hand"));
    private final HandSettings off = new HandSettings("Off ", () -> editing.is("Off Hand") && !linkHands.on());

    public Viewmodel() {
        super("Viewmodel", "Hand position, rotation and scale", Category.ANIMATIONS);
    }

    private final class HandSettings {
        final Settings.Number x, y, z, rx, ry, rz, scale;
        HandSettings(String p, java.util.function.BooleanSupplier vis) {
            x = add(new Settings.Number(p + "X", 0, -1, 1, 0.01), vis);
            y = add(new Settings.Number(p + "Y", 0, -1, 1, 0.01), vis);
            z = add(new Settings.Number(p + "Z", 0, -1, 1, 0.01), vis);
            rx = add(new Settings.Number(p + "Rotation X", 0, -180, 180, 1, "°"), vis);
            ry = add(new Settings.Number(p + "Rotation Y", 0, -180, 180, 1, "°"), vis);
            rz = add(new Settings.Number(p + "Rotation Z", 0, -180, 180, 1, "°"), vis);
            scale = add(new Settings.Number(p + "Scale", 1, 0.2, 2.0, 0.01, "x"), vis);
        }
    }

    /**
     * Applied right after vanilla pushes the hand matrix. side = +1 for a right arm, -1 for a left arm,
     * so positive X always moves the hand outward. Scale is applied around the hand's resting point.
     */
    public void apply(MatrixStack m, boolean mainHand, float side) {
        HandSettings h = mainHand || linkHands.on() ? main : off;
        m.translate(h.x.f() * side, h.y.f(), h.z.f());
        float px = 0.56f * side, py = -0.52f, pz = -0.72f; // vanilla resting position of the held item
        m.translate(px, py, pz);
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(h.ry.f() * side));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(h.rx.f()));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(h.rz.f() * side));
        float s = h.scale.f();
        m.scale(s, s, s);
        m.translate(-px, -py, -pz);
    }
}
