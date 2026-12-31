package com.yhy.autumnfloods.mixin.goldtool;

import com.yhy.autumnfloods.goldtool.GoldTools;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;

// 覆写 IForgeItemStack 的默认方法（本包 Mixin 版本注入不了接口默认方法）
@Mixin(ItemStack.class)
public abstract class ItemStackGoldMixin {
    public int getEnchantmentLevel(Enchantment enchantment) {
        ItemStack self = (ItemStack) (Object) this;
        int level = self.getItem().getEnchantmentLevel(self, enchantment);
        return GoldTools.baked(self) == enchantment ? Math.max(level, GoldTools.LEVEL) : level;
    }

    public Map<Enchantment, Integer> getAllEnchantments() {
        ItemStack self = (ItemStack) (Object) this;
        Map<Enchantment, Integer> all = self.getItem().getAllEnchantments(self);
        Enchantment baked = GoldTools.baked(self);
        if (baked != null) all.merge(baked, GoldTools.LEVEL, Math::max);
        return all;
    }
}
