package com.yhy.autumnfloods.flight;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class FlightEvents {
    private FlightEvents() {}

    // 换维度后客户端是新的玩家实例，重发能力；排在脚本监听之前。
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && FlightService.sustained(player)) {
            player.getAbilities().mayfly = true;
            player.onUpdateAbilities();
        }
    }
}
