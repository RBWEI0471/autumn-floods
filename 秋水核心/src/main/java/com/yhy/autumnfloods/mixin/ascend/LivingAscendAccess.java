package com.yhy.autumnfloods.mixin.ascend;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingAscendAccess {
    @Accessor("DATA_HEALTH_ID")
    static EntityDataAccessor<Float> autumnfloods$healthSlot() {
        throw new AssertionError();
    }
}
