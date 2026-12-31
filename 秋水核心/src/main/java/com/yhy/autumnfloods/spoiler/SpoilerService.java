package com.yhy.autumnfloods.spoiler;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 在某玩家的秋水手册里临时放开一个锁着的章节。只改客户端的手册锁，不动进度；
 * 计时在客户端，下线即锁回，服务端不存任何状态。
 */
public final class SpoilerService {
    public static final SpoilerService INSTANCE = new SpoilerService();

    private SpoilerService() {}

    public void reveal(ServerPlayer player, String chapter, int ticks) {
        SpoilerNetwork.send(player, new ResourceLocation(chapter), ticks);
    }
}
