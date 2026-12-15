package dev.aurora.client.mixin;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.modules.world.BiomeColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(net.minecraft.client.color.world.BiomeColors.class)
public abstract class BiomeColorsMixin {
    private static BiomeColors aurora$module() {
        return AuroraClient.ready() ? AuroraClient.modules().get(BiomeColors.class) : null;
    }

    @Inject(method = "getGrassColor", at = @At("HEAD"), cancellable = true)
    private static void aurora$grass(CallbackInfoReturnable<Integer> cir) {
        BiomeColors m = aurora$module();
        Integer c = m != null ? m.grass() : null;
        if (c != null) cir.setReturnValue(c);
    }

    @Inject(method = "getFoliageColor", at = @At("HEAD"), cancellable = true)
    private static void aurora$foliage(CallbackInfoReturnable<Integer> cir) {
        BiomeColors m = aurora$module();
        Integer c = m != null ? m.foliage() : null;
        if (c != null) cir.setReturnValue(c);
    }

    @Inject(method = "getWaterColor", at = @At("HEAD"), cancellable = true)
    private static void aurora$water(CallbackInfoReturnable<Integer> cir) {
        BiomeColors m = aurora$module();
        Integer c = m != null ? m.water() : null;
        if (c != null) cir.setReturnValue(c);
    }
}
