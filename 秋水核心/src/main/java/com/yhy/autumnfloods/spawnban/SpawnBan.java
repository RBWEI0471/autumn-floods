package com.yhy.autumnfloods.spawnban;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// 禁生名单见 SpawnBanService，这里只拦新生成：读档、传送和鹦鹉下肩放回的是已有生物。
@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class SpawnBan {
    // 区块生成自带的生物在事件里同样标为“从磁盘载入”，靠 worldGen 区分。
    private static int worldGen;
    private static int moving;

    private SpawnBan() {}

    public static void worldGen(int delta) { worldGen += delta; }
    public static void moving(int delta) { moving += delta; }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getEntity() instanceof Player) return;
        if (moving > 0 || event.loadedFromDisk() && worldGen == 0) return;
        if (SpawnBanService.INSTANCE.isBanned(level.getServer(), EntityType.getKey(event.getEntity().getType()).toString()))
            event.setCanceled(true);
    }
}
