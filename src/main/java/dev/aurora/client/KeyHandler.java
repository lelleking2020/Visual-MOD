package dev.aurora.client;

import dev.aurora.client.gui.ClickGuiScreen;
import dev.aurora.client.module.Module;
import dev.aurora.client.modules.settings.ClickGuiSettings;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/** Polls GLFW directly so keybinds work regardless of vanilla KeyBinding API changes. */
public final class KeyHandler {
    private static Map<Integer, Boolean> previous = new HashMap<>();
    private static Map<Integer, Boolean> current = new HashMap<>();
    private static long handle;

    private KeyHandler() {}

    public static void tick(MinecraftClient client) {
        if (!AuroraClient.ready()) return;
        for (Module m : AuroraClient.modules().all()) {
            if (m.isEnabled()) m.onTick();
        }
        if (client.getWindow() == null) return;
        handle = client.getWindow().getHandle();
        current = new HashMap<>();
        try {
            if (client.currentScreen != null) {
                // still sample keys so releasing inside a screen doesn't cause a false press later
                for (Integer k : previous.keySet()) isDown(k);
                return;
            }
            ClickGuiSettings gui = AuroraClient.modules().get(ClickGuiSettings.class);
            if (justPressed(gui.openKey.get())) {
                client.setScreen(new ClickGuiScreen());
                return;
            }
            for (Module m : AuroraClient.modules().all()) {
                if (m.isToggleable() && justPressed(m.keybind.get())) m.toggle();
            }
        } finally {
            previous = current;
        }
    }

    private static boolean isDown(int key) {
        return current.computeIfAbsent(key, k -> GLFW.glfwGetKey(handle, k) == GLFW.GLFW_PRESS);
    }

    private static boolean justPressed(int key) {
        if (key <= 0) return false;
        boolean down = isDown(key);
        return down && !previous.getOrDefault(key, false);
    }
}
