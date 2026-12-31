package com.yhy.autumnfloods.illusion;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

// 客户端区块里存的是源状态。凡是客户端自己计算、要和服务端结果对得上的地方（交互预测、方块事件、爆炸、
// 移动方块落定），都在这里把幻象处临时读成幻化方块，走和服务端同一套判断；移动、画面等其余时候仍按原方块。
public final class IllusionPrediction {
    private IllusionPrediction() {}
    private static Thread predicting;

    public static <T> T during(Supplier<T> action) {
        var previous = predicting;
        predicting = Thread.currentThread();
        try {
            return action.get();
        } finally {
            predicting = previous;
        }
    }

    public static void during(Runnable action) {
        during(() -> {
            action.run();
            return null;
        });
    }

    // 移动中的幻象落到客户端区块里：放源状态，并先登记标记，好让同一批落定的邻居更新读得到。
    public static BlockState landing(Level level, BlockPos pos, BlockState state, BlockState source) {
        if (!level.isClientSide() || source == null || state.isAir()) return state;
        IllusionService.mark(level.getChunkAt(pos), pos, source);
        return source;
    }

    private static boolean active() {
        return predicting != null && predicting == Thread.currentThread();
    }

    public static boolean hidden(LevelChunk chunk, BlockPos pos) {
        return active() && hidden(chunk, pos.getX(), pos.getY(), pos.getZ());
    }

    // 只有带标记的坐标才读区段：有标记说明坐标在建筑高度内。
    private static boolean hidden(LevelChunk chunk, int x, int y, int z) {
        var cache = IllusionService.cacheOf(chunk);
        if (cache == null) return false;
        var source = cache.get(IllusionService.localPos(x, y, z));
        return source != null && chunk.getSections()[chunk.getSectionIndex(y)].getBlockState(x & 15, y & 15, z & 15) == source;
    }

    public static BlockState block(LevelChunk chunk, BlockPos pos, BlockState state) {
        if (!active() || !IllusionService.marked(chunk, pos, state)) return state;
        return IllusionService.illusionState();
    }

    public static boolean fluidHidden(LevelChunk chunk, int x, int y, int z) {
        return active() && hidden(chunk, x, y, z);
    }
}
