package com.yhy.autumnfloods.mixin.media;

import at.petrak.hexcasting.common.items.magic.ItemMediaBattery;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 无限媒质瓶每秒改一次媒质量。原版与 Forge 默认把这当成换了物品：手上每秒下沉一次，挖掘进度也清零。
 * 咒法学没有覆写这两个 Forge 方法，这里直接补上；只有媒质量变化时视为同一件。
 */
@Mixin(value = ItemMediaBattery.class, remap = false)
public abstract class InfiniteFlaskHandMixin {
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        if (!slotChanged && autumnfloods$onlyMediaChanged(oldStack, newStack)) return false;
        return !oldStack.equals(newStack);
    }

    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        if (autumnfloods$onlyMediaChanged(oldStack, newStack)) return false;
        return !ItemStack.isSameItemSameTags(newStack, oldStack);
    }

    private static boolean autumnfloods$onlyMediaChanged(ItemStack oldStack, ItemStack newStack) {
        CompoundTag oldTag = oldStack.getTag();
        CompoundTag newTag = newStack.getTag();
        if (!newStack.is(oldStack.getItem()) || oldTag == null || newTag == null
                || !newTag.getBoolean("autumnfloods_infinite_flask")) return false;
        CompoundTag before = oldTag.copy();
        CompoundTag after = newTag.copy();
        before.remove("hexcasting:media");
        after.remove("hexcasting:media");
        return before.equals(after);
    }
}
