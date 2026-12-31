package com.yhy.autumnfloods.mixin.click;

import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.click.ClickMenu;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 流浪商人按距离结束交易；村民（Brain）的同类行为只管跟随，不结束交易。
@Mixin(TradeWithPlayerGoal.class)
public abstract class TradeClickMixin {
    @WrapOperation(method = "canUse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/npc/AbstractVillager;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"))
    private double af$remoteTrade(AbstractVillager trader, Entity entity, Operation<Double> original) {
        if (entity instanceof Player player && ((ClickMenu) player.containerMenu).autumnfloods$remote()) return 0;
        return original.call(trader, entity);
    }
}
