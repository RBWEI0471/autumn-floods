package com.yhy.autumnfloods.stealth;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** 由 ChunkMap.TrackedEntity 实现：按当前状态重新决定谁能看到实体。 */
public interface StealthTracked {
    void autumnfloods$refresh(List<ServerPlayer> players);
}
