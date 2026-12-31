package com.yhy.autumnfloods.mixin.observe;

import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PersistentEntitySectionManager.class)
public interface EntityManagerObserveAccess {
    @Invoker("processPendingLoads")
    void autumnfloods$processPendingLoads();

    @Accessor("permanentStorage")
    EntityPersistentStorage<?> autumnfloods$storage();
}
