package com.yhy.autumnfloods.ascend;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class AscendEvents {
    private static final AscendService ASCEND = AscendService.INSTANCE;

    private AscendEvents() {}

    @SubscribeEvent
    public static void tick(LivingEvent.LivingTickEvent event) {
        if (!event.getEntity().level().isClientSide) ASCEND.expire(event.getEntity());
    }

    // 死亡即清除；被取消的死亡不算。
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        ASCEND.clear(event.getEntity());
    }

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        ASCEND.clear(event.getEntity());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        ASCEND.clearAll();
    }
}
