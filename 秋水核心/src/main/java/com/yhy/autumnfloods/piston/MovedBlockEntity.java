package com.yhy.autumnfloods.piston;

import net.minecraft.nbt.CompoundTag;

/** 移动中的活塞方块随身带着原方块实体的数据，落地时写回。 */
public interface MovedBlockEntity {
    CompoundTag autumnfloods$moved();
    void autumnfloods$setMoved(CompoundTag tag);
}
