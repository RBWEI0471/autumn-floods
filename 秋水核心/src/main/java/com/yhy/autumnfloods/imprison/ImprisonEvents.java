package com.yhy.autumnfloods.imprison;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class ImprisonEvents {
    private ImprisonEvents() {}
    @SubscribeEvent public static void teleport(EntityTeleportEvent event) {
        if (ImprisonService.locked(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void travel(EntityTravelToDimensionEvent event) {
        if (ImprisonService.locked(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void knockback(LivingKnockBackEvent event) {
        if (ImprisonService.locked(event.getEntity())) event.setCanceled(true);
    }
}
