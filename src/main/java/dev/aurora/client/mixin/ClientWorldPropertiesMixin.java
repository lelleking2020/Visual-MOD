package dev.aurora.client.mixin;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.modules.sky.TimeChanger;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client-only time of day. The server's real time is still received and used for everything else. */
@Mixin(ClientWorld.Properties.class)
public abstract class ClientWorldPropertiesMixin {
    @Inject(method = "getTimeOfDay", at = @At("RETURN"), cancellable = true)
    private void aurora$timeOfDay(CallbackInfoReturnable<Long> cir) {
        if (!AuroraClient.ready()) return;
        TimeChanger tc = AuroraClient.modules().get(TimeChanger.class);
        if (tc != null && tc.isEnabled()) cir.setReturnValue(tc.timeOfDay(cir.getReturnValue()));
    }
}
