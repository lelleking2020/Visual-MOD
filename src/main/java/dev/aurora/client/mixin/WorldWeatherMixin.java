package dev.aurora.client.mixin;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.modules.sky.WeatherChanger;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Overrides rain/thunder strength for the client world only (visual weather). */
@Mixin(World.class)
public abstract class WorldWeatherMixin {
    private WeatherChanger aurora$active() {
        if (!AuroraClient.ready() || !((Object) this instanceof ClientWorld)) return null;
        WeatherChanger w = AuroraClient.modules().get(WeatherChanger.class);
        return w != null && w.isEnabled() ? w : null;
    }

    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
    private void aurora$rain(CallbackInfoReturnable<Float> cir) {
        WeatherChanger w = aurora$active();
        if (w != null) cir.setReturnValue(w.rain());
    }

    @Inject(method = "getThunderGradient", at = @At("HEAD"), cancellable = true)
    private void aurora$thunder(CallbackInfoReturnable<Float> cir) {
        WeatherChanger w = aurora$active();
        if (w != null) cir.setReturnValue(w.thunder());
    }
}
