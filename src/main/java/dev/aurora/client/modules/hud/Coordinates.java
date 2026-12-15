package dev.aurora.client.modules.hud;

import dev.aurora.client.module.HudModule;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

public class Coordinates extends HudModule {
    public final Settings.Mode layout = add(new Settings.Mode("Layout", "Stacked", "Stacked", "Single Line"));
    public final Settings.Bool decimals = add(new Settings.Bool("Decimals", false));
    public final Settings.Bool facing = add(new Settings.Bool("Show Facing", true));
    public final Settings.Bool otherDimension = add(new Settings.Bool("Nether/Overworld", true));
    public final Settings.Bool biome = add(new Settings.Bool("Show Biome", false));
    public final Settings.Bool accentLabels = add(new Settings.Bool("Accent Labels", true));

    public Coordinates() {
        super("Coordinates", "Position, facing and dimension coords", 0.005, 0.13, true);
    }

    private String fmt(double v) { return decimals.on() ? String.format("%.1f", v) : String.valueOf((int) Math.floor(v)); }

    private List<String[]> lines() {
        List<String[]> out = new ArrayList<>();
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        ClientWorld world = MinecraftClient.getInstance().world;
        if (p == null || world == null) return out;
        if (layout.is("Single Line")) {
            out.add(new String[]{"XYZ ", fmt(p.getX()) + " " + fmt(p.getY()) + " " + fmt(p.getZ())});
        } else {
            out.add(new String[]{"X ", fmt(p.getX())});
            out.add(new String[]{"Y ", fmt(p.getY())});
            out.add(new String[]{"Z ", fmt(p.getZ())});
        }
        if (facing.on()) {
            String dir = p.getHorizontalFacing().asString();
            out.add(new String[]{"Facing ", Character.toUpperCase(dir.charAt(0)) + dir.substring(1)});
        }
        if (otherDimension.on()) {
            var key = world.getRegistryKey();
            if (key == World.OVERWORLD) out.add(new String[]{"Nether ", fmt(p.getX() / 8) + " " + fmt(p.getZ() / 8)});
            else if (key == World.NETHER) out.add(new String[]{"Overworld ", fmt(p.getX() * 8) + " " + fmt(p.getZ() * 8)});
        }
        if (biome.on()) {
            String b = world.getBiome(p.getBlockPos()).getKey().map(k -> k.getValue().getPath()).orElse("unknown").replace('_', ' ');
            out.add(new String[]{"Biome ", b});
        }
        return out;
    }

    @Override
    public int width() {
        int w = 60;
        for (String[] l : lines()) w = Math.max(w, Render2D.width(l[0] + l[1]) + 10);
        return w;
    }

    @Override public int height() { return Math.max(1, lines().size()) * 10 + 5; }

    @Override
    public void draw(DrawContext ctx, float tickDelta, boolean editor) {
        List<String[]> ls = lines();
        drawBackground(ctx, width(), height());
        int y = 4;
        for (String[] l : ls) {
            label(ctx, l[0], 5, y, accentLabels.on() ? accent() : mute(text()));
            label(ctx, l[1], 5 + Render2D.width(l[0]), y, text());
            y += 10;
        }
    }
}
