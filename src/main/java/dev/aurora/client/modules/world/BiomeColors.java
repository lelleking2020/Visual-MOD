package dev.aurora.client.modules.world;

import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.setting.Settings;
import net.minecraft.client.MinecraftClient;

/** Recolours grass, leaves and water. Chunks are rebuilt (debounced) when a colour changes. */
public class BiomeColors extends Module {
    public final Settings.Mode preset = add(new Settings.Mode("Preset", "Custom", "Custom", "Autumn", "Cherry", "Frozen", "Tropical", "Twilight"));
    public final Settings.Bool grass = add(new Settings.Bool("Custom Grass", true));
    public final Settings.Color grassColor = add(new Settings.Color("Grass Colour", 0xFF6FCF5A, false, false), grass::on);
    public final Settings.Bool foliage = add(new Settings.Bool("Custom Foliage", true));
    public final Settings.Color foliageColor = add(new Settings.Color("Foliage Colour", 0xFF4FAE3B, false, false), foliage::on);
    public final Settings.Bool water = add(new Settings.Bool("Custom Water", false));
    public final Settings.Color waterColor = add(new Settings.Color("Water Colour", 0xFF3F76E4, false, false), water::on);

    private int dirtyTicks = -1;

    public BiomeColors() {
        super("Biome Colors", "Custom grass, foliage and water colours", Category.WORLD);
        Runnable mark = () -> { if (isEnabled()) dirtyTicks = 8; };
        grass.onChange(mark); grassColor.onChange(mark);
        foliage.onChange(mark); foliageColor.onChange(mark);
        water.onChange(mark); waterColor.onChange(mark);
        preset.onChange(this::applyPreset);
    }

    private void applyPreset() {
        switch (preset.get()) {
            case "Autumn" -> { grassColor.set(0xFFC9A64B); foliageColor.set(0xFFD9692B); waterColor.set(0xFF3D6A8A); }
            case "Cherry" -> { grassColor.set(0xFFB6D96B); foliageColor.set(0xFFF2A7C3); waterColor.set(0xFF5DB7DE); }
            case "Frozen" -> { grassColor.set(0xFF9FC7C0); foliageColor.set(0xFF8FB3B0); waterColor.set(0xFF3938C9); }
            case "Tropical" -> { grassColor.set(0xFF59D93B); foliageColor.set(0xFF2FB82A); waterColor.set(0xFF1FD6C5); }
            case "Twilight" -> { grassColor.set(0xFF5C6FB8); foliageColor.set(0xFF7A4FB8); waterColor.set(0xFF2A1F6B); }
            default -> { return; }
        }
        grass.set(true); foliage.set(true); water.set(true);
        dirtyTicks = 8;
    }

    @Override protected void onEnable() { reload(); }
    @Override protected void onDisable() { reload(); }
    @Override protected void onLoaded() { if (isEnabled()) dirtyTicks = 8; }

    @Override
    public void onTick() {
        if (dirtyTicks > 0 && --dirtyTicks == 0) { reload(); dirtyTicks = -1; }
    }

    private static void reload() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.worldRenderer != null && mc.world != null) mc.worldRenderer.reload();
    }

    public Integer grass() { return isEnabled() && grass.on() ? grassColor.get() | 0xFF000000 : null; }
    public Integer foliage() { return isEnabled() && foliage.on() ? foliageColor.get() | 0xFF000000 : null; }
    public Integer water() { return isEnabled() && water.on() ? waterColor.get() | 0xFF000000 : null; }
}
