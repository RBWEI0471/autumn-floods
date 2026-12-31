package com.yhy.autumnfloods.light;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class LightEvents {
    private LightEvents() {}

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) LightService.INSTANCE.tick(event.getServer());
    }

    // 护甲和减伤算完后放大最终伤害，不换伤害类型。
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void damage(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide) return;
        double weak = LightEffects.vulnerability(event.getEntity().getUUID());
        double tough = LightEffects.toughness(event.getEntity().getUUID());
        if (weak > 0 || tough > 0) event.setAmount((float) (event.getAmount() * (1 + weak) / (1 + tough)));
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        LightService.INSTANCE.clear();
    }
}
