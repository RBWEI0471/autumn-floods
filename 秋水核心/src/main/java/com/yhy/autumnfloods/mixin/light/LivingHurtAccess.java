package com.yhy.autumnfloods.mixin.light;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingHurtAccess {
    @Accessor("lastHurt") float autumnfloods$lastHurt();
    @Accessor("lastHurt") void autumnfloods$lastHurt(float amount);
}
