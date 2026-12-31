package com.yhy.autumnfloods.observe;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.common.world.ForgeChunkManager;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** 以归属记录为准：读档恢复前丢掉记录里没有的票，开服后补齐 Forge 存档里缺失的票。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ObserveSetup {
    private ObserveSetup() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        MinecraftForge.EVENT_BUS.addListener(ObserveSetup::restore);
        event.enqueueWork(() -> ForgeChunkManager.setForcedChunkLoadingCallback(AutumnFloods.ID, (level, helper) ->
                helper.getEntityTickets().forEach((owner, tickets) -> {
                    for (long chunk : tickets.getSecond()) {
                        var pos = new ChunkPos(chunk);
                        if (!ObserveService.INSTANCE.isForced(level, owner, pos.x, pos.z))
                            helper.removeTicket(owner, chunk, true);
                    }
                })));
    }

    /** Forge 的强加载票和归属记录是分开存的。票丢了记录还在，施放时会以为已经保持，这里补回来。已有的票不动。 */
    private static void restore(ServerStartedEvent event) {
        var data = ObserveData.get(event.getServer());
        event.getServer().getAllLevels().forEach(level -> data.forEach(level.dimension().location(), (owner, chunk) -> {
            var pos = new ChunkPos(chunk);
            ForgeChunkManager.forceChunk(level, AutumnFloods.ID, owner, pos.x, pos.z, true, true);
        }));
    }
}
