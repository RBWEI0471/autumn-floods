package com.yhy.autumnfloods.skyfire;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class SkyFireEvents {
    private SkyFireEvents() {}

    @SubscribeEvent public static void spare(ExplosionEvent.Detonate event) {
        if (event.getExplosion() instanceof SkyFireService.Blast blast && blast.spare != null)
            event.getAffectedEntities().remove(blast.spare);
    }

    @SubscribeEvent public static void drops(EntityJoinLevelEvent event) {
        if (SkyFireService.clearing
                && (event.getEntity() instanceof ItemEntity || event.getEntity() instanceof ExperienceOrb))
            event.setCanceled(true);
    }
}
