package com.yhy.autumnfloods.piston;

import ram.talia.hexal.common.blocks.BlockRelay;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import ram.talia.hexal.api.mediafieditems.MediafiedItemManager;
import ram.talia.hexal.common.blocks.entity.BlockEntityMediafiedStorage;

public final class PistonService {
    private static final ThreadLocal<Map<BlockPos, CompoundTag>> MOVING = ThreadLocal.withInitial(HashMap::new);

    private PistonService() {}

    public static boolean blocksPiston(BlockState state) {
        if (!state.hasBlockEntity()) return false;
        if (state.is(Blocks.MOVING_PISTON)) return true;
        // 中继器按位置记连接，推走后邻居仍指向旧位置。
        if (state.getBlock() instanceof BlockRelay) return true;
        return state.is(Blocks.JUKEBOX) && state.getValue(JukeboxBlock.HAS_RECORD);
    }

    public static boolean isDoubleChest(BlockState state) {
        return state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE;
    }

    /** 方块还没被替换时先摘下方块实体，否则移除回调会把内容物撒出来。 */
    public static void detach(Level level, List<BlockPos> toPush, Direction moving) {
        Map<BlockPos, CompoundTag> moved = MOVING.get();
        moved.clear();
        for (BlockPos pos : toPush) {
            if (!level.getBlockState(pos).hasBlockEntity()) continue;
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity == null) continue;
            moved.put(pos.relative(moving), entity.saveWithFullMetadata());
            // 物元管理器仍弱引用旧对象，移动途中不注销的话物元图案和界面还能从里面取物。
            if (entity instanceof BlockEntityMediafiedStorage storage) MediafiedItemManager.removeStorage(storage.getUuid());
            level.removeBlockEntity(pos);
        }
    }

    public static void attach(BlockEntity movingPiston) {
        CompoundTag tag = MOVING.get().remove(movingPiston.getBlockPos());
        if (tag != null) ((MovedBlockEntity) movingPiston).autumnfloods$setMoved(tag);
    }

    public static void restore(Level level, BlockPos pos, CompoundTag tag) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null) return;
        entity.load(tag);
        entity.setChanged();
        BlockState state = level.getBlockState(pos);
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
    }
}
