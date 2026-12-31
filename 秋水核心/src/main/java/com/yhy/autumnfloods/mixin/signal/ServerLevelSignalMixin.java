package com.yhy.autumnfloods.mixin.signal;

import com.yhy.autumnfloods.signal.SignalService;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.WritableLevelData;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 充能叠加在红石查询结果上。查询是接口默认方法，这里给 ServerLevel 补同名实现；
 * 继承 Level 是为了让重混淆认得这几个方法名。
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelSignalMixin extends Level {
    private ServerLevelSignalMixin(WritableLevelData data, ResourceKey<Level> dimension, RegistryAccess registries,
            Holder<DimensionType> type, Supplier<ProfilerFiller> profiler, boolean client, boolean debug, long seed, int depth) {
        super(data, dimension, registries, type, profiler, client, debug, seed, depth);
    }

    @Override
    public int getSignal(BlockPos pos, Direction direction) {
        return Math.max(super.getSignal(pos, direction), SignalService.signal(this, pos, direction));
    }

    @Override
    public boolean hasNeighborSignal(BlockPos pos) {
        return SignalService.hasInput(this, pos) || super.hasNeighborSignal(pos);
    }

    @Override
    public int getBestNeighborSignal(BlockPos pos) {
        return Math.max(super.getBestNeighborSignal(pos), SignalService.input(this, pos));
    }
}
