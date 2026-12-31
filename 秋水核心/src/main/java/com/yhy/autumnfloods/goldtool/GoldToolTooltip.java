package com.yhy.autumnfloods.goldtool;

import com.yhy.autumnfloods.AutumnFloods;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 提示里斜体列出内置附魔；物品上另有较低等级时合成一行并在括号里标原等级。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class GoldToolTooltip {
    private GoldToolTooltip() {}

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        Enchantment baked = GoldTools.baked(event.getItemStack());
        if (baked == null) return;
        int written = EnchantmentHelper.getTagEnchantmentLevel(baked, event.getItemStack());
        if (written >= GoldTools.LEVEL) return;
        List<Component> lines = event.getToolTip();
        Component line = baked.getFullname(GoldTools.LEVEL).copy().withStyle(ChatFormatting.ITALIC);
        if (written > 0) {
            Component original = baked.getFullname(written);
            lines.removeIf(original::equals);
            line = Component.translatable("%s（%s）", line, original).withStyle(ChatFormatting.GRAY);
        }
        lines.add(Math.min(1, lines.size()), line);
    }
}
