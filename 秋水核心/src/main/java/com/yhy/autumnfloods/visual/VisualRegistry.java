package com.yhy.autumnfloods.visual;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class VisualRegistry {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, AutumnFloods.ID);
    public static final RegistryObject<EntityType<ImpressionEntity>> IMPRESSION = ENTITIES.register("impression",
            () -> EntityType.Builder.<ImpressionEntity>of(ImpressionEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).fireImmune().clientTrackingRange(8).updateInterval(1)
                    .build(AutumnFloods.ID + ":impression"));

    private VisualRegistry() {}

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
    }
}
