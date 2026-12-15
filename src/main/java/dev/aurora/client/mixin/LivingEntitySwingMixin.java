package dev.aurora.client.mixin;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.modules.animations.SlowSwing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only the client-side swing animation length changes; attack cooldown lives elsewhere and is untouched. */
@Mixin(LivingEntity.class)
public abstract class LivingEntitySwingMixin {
    @Inject(method = "getHandSwingDuration", at = @At("RETURN"), cancellable = true)
    private void aurora$swingDuration(CallbackInfoReturnable<Integer> cir) {
        if (!AuroraClient.ready()) return;
        SlowSwing swing = AuroraClient.modules().get(SlowSwing.class);
        if (swing == null || !swing.isEnabled()) return;
        Object self = this;
        if (!swing.otherPlayers.on() && self != MinecraftClient.getInstance().player) return;
        cir.setReturnValue(swing.modify(cir.getReturnValue()));
    }
}
