package dev.aurora.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.aurora.client.AuroraClient;
import dev.aurora.client.modules.animations.Viewmodel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks right after vanilla pushes the first-person hand matrix. Uses MixinExtras @Local so the
 * handler does not depend on the exact parameter list of renderFirstPersonItem.
 */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", shift = At.Shift.AFTER, ordinal = 0))
    private void aurora$viewmodel(CallbackInfo ci, @Local(argsOnly = true) MatrixStack matrices, @Local(argsOnly = true) Hand hand) {
        if (!AuroraClient.ready()) return;
        Viewmodel vm = AuroraClient.modules().get(Viewmodel.class);
        if (vm == null || !vm.isEnabled()) return;
        var player = MinecraftClient.getInstance().player;
        if (player == null) return;
        boolean main = hand == Hand.MAIN_HAND;
        Arm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
        vm.apply(matrices, main, arm == Arm.RIGHT ? 1f : -1f);
    }
}
