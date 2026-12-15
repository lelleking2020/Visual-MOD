package dev.aurora.client.modules.settings;

import dev.aurora.client.gui.HudEditorScreen;
import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.setting.Settings;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

public class ClickGuiSettings extends Module {
    public final Settings.Key openKey = add(new Settings.Key("Open Key", GLFW.GLFW_KEY_RIGHT_SHIFT));
    public final Settings.Number guiScale = add(new Settings.Number("GUI Size", 1.0, 0.75, 1.5, 0.05, "x"));
    public final Settings.Bool blurBackground = add(new Settings.Bool("Dim Background", true));
    public final Settings.Bool openAnimation = add(new Settings.Bool("Open Animation", true));
    public final Settings.Bool rememberCategory = add(new Settings.Bool("Remember Category", true));
    public final Settings.Action editHud = add(new Settings.Action("Open HUD Editor",
            () -> MinecraftClient.getInstance().setScreen(new HudEditorScreen(MinecraftClient.getInstance().currentScreen))));

    public String lastCategory = "";

    public ClickGuiSettings() {
        super("Click GUI", "Menu key, size and behaviour", Category.SETTINGS, false, true);
    }
}
