package com.yhy.autumnfloods.phase;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class PhaseEvents {
    private PhaseEvents() {}

    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player && PhaseService.INSTANCE.isPhasing(event.getTarget()))
            PhaseNetwork.send(player, event.getTarget());
    }
}
