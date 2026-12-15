package dev.aurora.client.modules.effects;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.gui.Notifications;
import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.modules.iface.Theme;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.Anim;
import dev.aurora.client.util.ColorUtil;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;

/**
 * Floating text anchored to a world position. Rendered on the HUD layer by projecting the
 * anchor through the first-person camera, so it always faces you and is never clipped by blocks.
 * Use "|" in the text for multiple lines.
 */
public class TextInAir extends Module {
    public final Settings.Text text = add(new Settings.Text("Text", "Welcome home|Aurora", 96));
    public final Settings.Mode style = add(new Settings.Mode("Colour Style", "Gradient", "Solid", "Gradient", "Rainbow", "Wave"));
    public final Settings.Bool useTheme = add(new Settings.Bool("Use Theme Colours", true));
    public final Settings.Color colorA = add(new Settings.Color("Colour 1", 0xFFFFFFFF), () -> !useTheme.on());
    public final Settings.Color colorB = add(new Settings.Color("Colour 2", 0xFF8AB4FF), () -> !useTheme.on() && !style.is("Solid"));
    public final Settings.Mode animation = add(new Settings.Mode("Animation", "Float", "None", "Float", "Pulse", "Wave Letters"));
    public final Settings.Number size = add(new Settings.Number("Text Size", 1.0, 0.25, 5.0, 0.05, "x"));
    public final Settings.Number opacity = add(new Settings.Number("Opacity", 1.0, 0.1, 1.0, 0.05));
    public final Settings.Bool background = add(new Settings.Bool("Background", true));
    public final Settings.Color backgroundColor = add(new Settings.Color("Background Colour", 0x80000000), background::on);
    public final Settings.Bool shadow = add(new Settings.Bool("Shadow", true));
    public final Settings.Number maxDistance = add(new Settings.Number("View Distance", 64, 8, 256, 4, " blocks"));
    public final Settings.Number posX = add(new Settings.Number("px", 0, -3.0E7, 3.0E7, 0, "", true));
    public final Settings.Number posY = add(new Settings.Number("py", 80, -2048, 4096, 0, "", true));
    public final Settings.Number posZ = add(new Settings.Number("pz", 0, -3.0E7, 3.0E7, 0, "", true));
    public final Settings.Label where = add(new Settings.Label("Anchor", () -> String.format("%.1f, %.1f, %.1f", posX.get(), posY.get(), posZ.get())));
    public final Settings.Action place = add(new Settings.Action("Place In Front Of Me", this::placeHere));

    private float fade;
    private final Anim.Timer timer = new Anim.Timer();

    public TextInAir() {
        super("Text In Air", "Customisable floating text in the world", Category.EFFECTS);
    }

    private void placeHere() {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p == null) return;
        Vec3d look = p.getRotationVec(1f);
        Vec3d at = p.getEyePos().add(look.x * 3, look.y * 3 + 0.5, look.z * 3);
        posX.set(at.x); posY.set(at.y); posZ.set(at.z);
        if (!isEnabled()) setEnabled(true);
        Notifications.push("Text In Air", "Placed at your crosshair", true);
    }

    @Override protected void onEnable() { fade = 0f; }

    public void render(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || !mc.options.getPerspective().isFirstPerson()) return;
        float dt = timer.tick();
        fade = Anim.approach(fade, 1f, 5f, dt);

        double time = System.currentTimeMillis() / 1000.0;
        double bob = animation.is("Float") ? Math.sin(time * 1.6) * 0.12 : 0;
        Vec3d eye = p.getCameraPosVec(tickDelta);
        Vec3d d = new Vec3d(posX.get() - eye.x, posY.get() + bob - eye.y, posZ.get() - eye.z);
        double dist = d.length();
        if (dist > maxDistance.get()) return;

        double yaw = Math.toRadians(p.getYaw(tickDelta));
        double pitch = Math.toRadians(p.getPitch(tickDelta));
        double sy = Math.sin(yaw), cy = Math.cos(yaw), sp = Math.sin(pitch), cp = Math.cos(pitch);
        // camera basis (Minecraft: yaw 0 looks toward +Z)
        double fx = -sy * cp, fy = -sp, fz = cy * cp;
        double rx = -cy, rz = -sy;
        double ux = -sy * sp, uy = cp, uz = cy * sp;
        double zc = d.x * fx + d.y * fy + d.z * fz;
        if (zc < 0.1) return;
        double xc = d.x * rx + d.z * rz;
        double yc = d.x * ux + d.y * uy + d.z * uz;

        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        double fov = Math.toRadians(mc.options.getFov().getValue());
        double f = 1.0 / Math.tan(fov / 2);
        double aspect = sw / (double) sh;
        double sx = (xc * f / (aspect * zc) + 1) / 2 * sw;
        double syScreen = (1 - yc * f / zc) / 2 * sh;
        // same world size as a vanilla name tag (0.025 blocks per font pixel) times the user's size
        float scale = (float) (0.025 * size.get() * (sh / 2.0) * f / zc);
        if (scale < 0.05f) return;

        float distFade = (float) Math.min(1, (maxDistance.get() - dist) / 6.0);
        float alpha = opacity.f() * fade * distFade;
        if (animation.is("Pulse")) alpha *= (float) (0.7 + 0.3 * Math.sin(time * 3));

        Theme theme = AuroraClient.modules().get(Theme.class);
        int a = useTheme.on() ? theme.accent() : colorA.color();
        int b = useTheme.on() ? theme.accent2() : colorB.color(700);
        if (useTheme.on() && style.is("Solid")) a = 0xFFFFFFFF;

        String[] lines = text.get().split("\\|");
        int lineH = 10;
        int maxW = 0;
        for (String l : lines) maxW = Math.max(maxW, Render2D.width(l));
        int totalH = lines.length * lineH;

        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.translate((float) sx, (float) syScreen);
        m.scale(scale, scale);
        if (background.on()) {
            Render2D.roundRect(ctx, -maxW / 2 - 4, -totalH / 2 - 3, maxW + 8, totalH + 4, 3, ColorUtil.fade(backgroundColor.color(), alpha));
        }
        int y = -totalH / 2;
        for (String l : lines) {
            int x = -Render2D.width(l) / 2;
            if (animation.is("Wave Letters")) {
                int cx = x;
                for (int i = 0; i < l.length(); i++) {
                    String ch = String.valueOf(l.charAt(i));
                    int off = (int) Math.round(Math.sin(time * 4 + i * 0.55) * 1.5);
                    int col = colourAt(i, l.length(), a, b);
                    Render2D.text(ctx, ch, cx, y + off, ColorUtil.fade(col, alpha), shadow.on());
                    cx += Render2D.width(ch);
                }
            } else {
                Render2D.styledText(ctx, l, x, y, style.get(), a, b, shadow.on(), alpha);
            }
            y += lineH;
        }
        m.popMatrix();
    }

    private int colourAt(int i, int n, int a, int b) {
        return switch (style.get()) {
            case "Solid" -> a;
            case "Rainbow" -> ColorUtil.rainbow(-i * 120L, 0.7f, 1f);
            case "Wave" -> ColorUtil.wave(a, b, -i * 90L, 2200);
            default -> ColorUtil.lerp(a, b, i / (float) Math.max(1, n - 1));
        };
    }
}
