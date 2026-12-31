package com.yhy.autumnfloods.signal;

import dev.latvian.mods.kubejs.core.ServerLevelKJS;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.Blocks;

public final class SignalService {
    public static final SignalService INSTANCE = new SignalService();
    private static final String SAVE_KEY = "homo:redstone_charges";
    private static final Map<ServerLevel, Map<BlockPos, long[]>> LEVELS = new WeakHashMap<>();

    private SignalService() {}

    private static CompoundTag saved(ServerLevel level) {
        CompoundTag data = ((ServerLevelKJS) level).kjs$getPersistentData();
        if (!data.contains(SAVE_KEY)) data.put(SAVE_KEY, new CompoundTag());
        return data.getCompound(SAVE_KEY);
    }

    static void restore(ServerLevel level) {
        CompoundTag saved = saved(level);
        Map<BlockPos, long[]> charges = new HashMap<>();
        for (String key : saved.getAllKeys()) {
            charges.put(BlockPos.of(Long.parseLong(key)), saved.getLongArray(key));
        }
        LEVELS.put(level, charges);
    }

    public void charge(ServerLevel level, BlockPos pos, long ticks, boolean strong) {
        if (ticks <= 0) throw new IllegalArgumentException("充能刻数须大于 0：" + ticks);
        Map<BlockPos, long[]> charges = charges(level);
        long now = level.getGameTime();
        long[] charge = {ticks > Long.MAX_VALUE - now ? Long.MAX_VALUE : now + ticks, strong ? 2 : 1};
        charges.put(pos.immutable(), charge);
        saved(level).putLongArray(key(pos), charge);
        notifyNeighbors(level, pos);
    }

    /** 提前解除充能；原本没有记录时返回 false。 */
    public boolean release(ServerLevel level, BlockPos pos) {
        if (charges(level).remove(pos) == null) return false;
        saved(level).remove(key(pos));
        notifyNeighbors(level, pos);
        return true;
    }

    /** 剩余刻数，未充能为 0。 */
    public long remaining(ServerLevel level, BlockPos pos) {
        long[] charge = charges(level).get(pos);
        return charge == null ? 0 : Math.max(0, charge[0] - level.getGameTime());
    }

    public boolean isStrong(ServerLevel level, BlockPos pos) {
        return remaining(level, pos) > 0 && charges(level).get(pos)[1] == 2;
    }

    private static Map<BlockPos, long[]> charges(ServerLevel level) {
        if (!LEVELS.containsKey(level)) restore(level);
        return LEVELS.get(level);
    }

    static void tick(ServerLevel level) {
        Map<BlockPos, long[]> charges = LEVELS.get(level);
        if (charges == null || charges.isEmpty()) return;
        long tick = level.getGameTime();
        var expired = new ArrayList<BlockPos>();
        var iterator = charges.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            BlockPos pos = entry.getKey();
            // 未加载时保留到期记录，区块重新加载后再通知电路断电。
            if (entry.getValue()[0] > tick || !level.hasChunkAt(pos)) continue;
            iterator.remove();
            saved(level).remove(key(pos));
            expired.add(pos);
        }
        for (BlockPos pos : expired) notifyNeighbors(level, pos);
    }

    static void clear() {
        LEVELS.clear();
    }

    private static String key(BlockPos pos) {
        return Long.toString(pos.asLong());
    }

    private static int mode(SignalGetter world, BlockPos pos) {
        if (!(world instanceof ServerLevel level)) return 0;
        Map<BlockPos, long[]> charges = LEVELS.get(level);
        if (charges == null || charges.isEmpty()) return 0;
        long[] charge = charges.get(pos);
        if (charge == null || charge[0] <= level.getGameTime() || level.getBlockState(pos).isAir()) return 0;
        return (int) charge[1];
    }

    public static int signal(SignalGetter world, BlockPos source, Direction towardsSource) {
        int mode = mode(world, source);
        if (mode == 0) return 0;
        // 原版传入的是接收方指向信号源的方向。
        if (mode == 1 && world.getBlockState(source.relative(towardsSource.getOpposite())).is(Blocks.REDSTONE_WIRE)) {
            return 0;
        }
        return 15;
    }

    public static int input(SignalGetter world, BlockPos pos) {
        return mode(world, pos) == 0 ? 0 : 15;
    }

    public static boolean hasInput(SignalGetter world, BlockPos pos) {
        return mode(world, pos) != 0;
    }

    private static void notifyNeighbors(ServerLevel level, BlockPos pos) {
        var block = level.getBlockState(pos).getBlock();
        level.neighborChanged(pos, block, pos);
        level.updateNeighborsAt(pos, block);
    }
}
