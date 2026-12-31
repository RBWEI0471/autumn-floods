package com.yhy.autumnfloods.illusion;

import dev.latvian.mods.kubejs.block.entity.BlockEntityInfo;
import dev.latvian.mods.kubejs.block.entity.BlockEntityJS;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

final class IllusionBlockEntity extends BlockEntityJS {
    volatile BlockState source;
    LevelChunk owner;

    IllusionBlockEntity(BlockPos pos, BlockState state, BlockEntityInfo info) {
        super(pos, state, info);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        IllusionService.autumnIllusionLoaded(this);
    }

    // 客户端只需要知道这里是幻象：整区块包里的条目不带数据，也不单独发方块实体包。
    @Override
    public CompoundTag getUpdateTag() {
        return new CompoundTag();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return null;
    }
}
