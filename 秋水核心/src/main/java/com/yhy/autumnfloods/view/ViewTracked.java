package com.yhy.autumnfloods.view;

import net.minecraft.server.level.ServerPlayer;

/** 由实体追踪记录的 mixin 实现：该玩家的客户端是否拿得到这个实体。 */
public interface ViewTracked {
    boolean autumnfloods$seenBy(ServerPlayer player);
}
