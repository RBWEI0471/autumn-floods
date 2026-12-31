package com.yhy.autumnfloods.mixin.goldtool;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 金质挖掘工具的可采集等级按钻石算，挖掘速度不变
@Mixin(DiggerItem.class)
public abstract class DiggerItemGoldMixin {
    @ModifyExpressionValue(method = "isCorrectToolForDrops(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/BlockState;)Z",
            remap = false, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/DiggerItem;getTier()Lnet/minecraft/world/item/Tier;", remap = true))
    private Tier autumnfloods$goldLevel(Tier tier) {
        return tier == Tiers.GOLD ? Tiers.DIAMOND : tier;
    }
}
