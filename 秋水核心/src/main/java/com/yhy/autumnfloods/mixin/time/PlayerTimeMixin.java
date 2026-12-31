package com.yhy.autumnfloods.mixin.time;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.time.TimeState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemCooldowns;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(Player.class)
public abstract class PlayerTimeMixin {
    @WrapOperation(method="tick",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/player/Player;attackStrengthTicker:I",opcode=Opcodes.PUTFIELD))
    private void autumnfloods$attack(Player player,int value,Operation<Void> original){original.call(player,value-1+TimeState.counterStep(player));}
    @WrapWithCondition(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemCooldowns;tick()V"))
    private boolean autumnfloods$cooldowns(ItemCooldowns cooldowns){return TimeState.counterStep((Player)(Object)this)!=0;}
}
