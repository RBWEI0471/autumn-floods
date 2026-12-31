package com.yhy.autumnfloods.illusion;

import net.minecraft.world.level.block.state.BlockState;

// 被活塞推动中的幻象：记下它的源状态，普通移动方块为 null。
public interface IllusionMoving {
    BlockState autumnfloods$illusionSource();
    void autumnfloods$illusionSource(BlockState source);
}
