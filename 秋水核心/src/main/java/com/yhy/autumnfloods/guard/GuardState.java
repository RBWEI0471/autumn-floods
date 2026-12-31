package com.yhy.autumnfloods.guard;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class GuardState {
    private List<GuardRegions.Region> source;
    private List<GuardRegions.Region> here = List.of();
    private long rejections;
    public long rejections() { return rejections; }
    public void rejected() { rejections++; }

    public boolean hasRegions(Level level) {
        if (level.isClientSide || level.getServer() == null) return false;
        var all = GuardRegions.get(level.getServer());
        // 解析结果按 guard_version 换新对象，换了才重新按维度筛。
        if (all != source) {
            String dimension = level.dimension().location().toString();
            here = all.stream().filter(region -> region.dimension().equals(dimension)).toList();
            source = all;
        }
        return !here.isEmpty();
    }

    public boolean contains(Level level, BlockPos pos) {
        if (!hasRegions(level)) return false;
        String dimension = level.dimension().location().toString();
        for (var region : here) if (region.contains(dimension, pos)) return true;
        return false;
    }

    public static boolean disallows(BlockState before, BlockState after) {
        return !before.isAir() && before.getBlock()!=after.getBlock() && !(before.liquid() && after.isAir());
    }
}
