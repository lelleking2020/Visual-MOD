package dev.aurora.client;

import dev.aurora.client.config.ConfigManager;
import dev.aurora.client.gui.HudRenderer;
import dev.aurora.client.module.ModuleManager;
import dev.aurora.client.modules.hud.Crosshair;
import dev.aurora.client.spotify.SpotifyService;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AuroraClient implements ClientModInitializer {
    public static final String MOD_ID = "aurora";
    public static final Logger LOGGER = LoggerFactory.getLogger("Aurora");

    private static ModuleManager modules;
    private static ConfigManager config;

    public static ModuleManager modules() { return modules; }
    public static ConfigManager config() { return config; }
    /** Mixins can run before init; they must check this first. */
    public static boolean ready() { return modules != null; }

    @Override
    public void onInitializeClient() {
        modules = new ModuleManager();
        modules.init();
        config = new ConfigManager();
        config.loadActive();

        HudElementRegistry.addLast(Identifier.of(MOD_ID, "hud"), HudRenderer::render);
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (ctx, tickCounter) -> {
            Crosshair ch = modules.get(Crosshair.class);
            if (ch != null && ch.isEnabled()) ch.render(ctx);
            else original.render(ctx, tickCounter);
        });

        ClientTickEvents.END_CLIENT_TICK.register(KeyHandler::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            config.saveActive();
            SpotifyService.get().shutdown();
        });

        SpotifyService.get().start();
        LOGGER.info("Aurora Visual Client loaded ({} modules)", modules.all().size());
    }
}
