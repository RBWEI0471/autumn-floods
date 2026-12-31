package com.yhy.autumnfloods.goldtool;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/** 金质工具查询时叠加内置附魔，不写进物品数据：剑抢夺 III，其余时运 III。 */
public final class GoldTools {
    public static final int LEVEL = 3;

    private GoldTools() {}

    public static Enchantment baked(ItemStack stack) {
        if (!(stack.getItem() instanceof TieredItem item) || item.getTier() != Tiers.GOLD) return null;
        return item instanceof SwordItem ? Enchantments.MOB_LOOTING : Enchantments.BLOCK_FORTUNE;
    }
}
