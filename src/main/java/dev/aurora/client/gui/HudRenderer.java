package dev.aurora.client.gui;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.module.HudModule;
import dev.aurora.client.modules.effects.TextInAir;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import org.joml.Matrix3x2fStack;

public final class HudRenderer {
    private HudRenderer() {}

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        if (!AuroraClient.ready()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden || mc.player == null) return;
        float tickDelta = tickCounter.getTickProgress(true);
        boolean editor = mc.currentScreen instanceof HudEditorScreen;

        TextInAir floating = AuroraClient.modules().get(TextInAir.class);
        if (floating != null && floating.isEnabled() && !editor) floating.render(ctx, tickDelta);

        for (HudModule h : AuroraClient.modules().hudModules()) {
            if (!h.isEnabled()) continue;
            Matrix3x2fStack m = ctx.getMatrices();
            m.pushMatrix();
            m.translate(h.screenX(), h.screenY());
            m.scale(h.scale.f(), h.scale.f());
            h.draw(ctx, tickDelta, editor);
            m.popMatrix();
        }

        Notifications.render(ctx);
    }
}
