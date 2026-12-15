package dev.aurora.client.modules.hud;

import dev.aurora.client.module.HudModule;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.ColorUtil;
import dev.aurora.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class ArmorHud extends HudModule {
    public final Settings.Mode orientation = add(new Settings.Mode("Orientation", "Vertical", "Vertical", "Horizontal"));
    public final Settings.Mode durability = add(new Settings.Mode("Durability", "Percent", "None", "Number", "Percent", "Bar"));
    public final Settings.Bool mainHand = add(new Settings.Bool("Show Held Item", true));
    public final Settings.Bool emptySlots = add(new Settings.Bool("Show Empty Slots", false));
    public final Settings.Bool colorDurability = add(new Settings.Bool("Colour Durability", true));

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public ArmorHud() {
        super("Armor HUD", "Armour pieces with durability", 0.005, 0.35, false);
    }

    private List<ItemStack> stacks() {
        List<ItemStack> out = new ArrayList<>();
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p == null) return out;
        for (EquipmentSlot s : ARMOR) {
            ItemStack st = p.getEquippedStack(s);
            if (!st.isEmpty() || emptySlots.on()) out.add(st);
        }
        if (mainHand.on() && !p.getMainHandStack().isEmpty()) out.add(p.getMainHandStack());
        return out;
    }

    private boolean vertical() { return orientation.is("Vertical"); }
    private int cellW() { return vertical() ? 18 + (durability.is("Number") || durability.is("Percent") ? 30 : 0) : 20; }
    private int cellH() { return vertical() ? 18 : 18 + (durability.is("Number") || durability.is("Percent") ? 10 : 0); }

    @Override public int width() { int n = Math.max(1, stacks().size()); return vertical() ? cellW() + 6 : n * cellW() + 6; }
    @Override public int height() { int n = Math.max(1, stacks().size()); return vertical() ? n * cellH() + 6 : cellH() + 6; }

    @Override
    public void draw(DrawContext ctx, float tickDelta, boolean editor) {
        drawBackground(ctx, width(), height());
        List<ItemStack> list = stacks();
        int i = 0;
        for (ItemStack st : list) {
            int x = 3 + (vertical() ? 0 : i * cellW());
            int y = 3 + (vertical() ? i * cellH() : 0);
            if (st.isEmpty()) {
                Render2D.roundRect(ctx, x + 1, y + 1, 16, 16, 3, ColorUtil.fade(text(), 0.12f));
            } else {
                ctx.drawItem(st, x + 1, y + 1);
                if (durability.is("Bar")) ctx.drawStackOverlay(Render2D.font(), st, x + 1, y + 1);
                else if (st.getCount() > 1) ctx.drawStackOverlay(Render2D.font(), st, x + 1, y + 1);
                drawDurability(ctx, st, x, y);
            }
            i++;
        }
        if (list.isEmpty() && editor) label(ctx, "Armor", 4, 6, mute(text()));
    }

    private void drawDurability(DrawContext ctx, ItemStack st, int x, int y) {
        if (!st.isDamageable() || durability.is("None") || durability.is("Bar")) return;
        int max = st.getMaxDamage();
        int left = max - st.getDamage();
        float frac = max == 0 ? 1 : left / (float) max;
        String s = durability.is("Percent") ? Math.round(frac * 100) + "%" : String.valueOf(left);
        int col = colorDurability.on() ? ColorUtil.lerp(0xFFFF5C5C, 0xFF7CFF9B, frac) : text();
        if (vertical()) label(ctx, s, x + 21, y + 5, col);
        else label(ctx, s, x + 10 - Render2D.width(s) / 2, y + 19, col);
    }
}
