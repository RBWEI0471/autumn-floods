package com.yhy.autumnfloods.illusion;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

// 区块缓存与方块实体快照供碰撞、红石和光照线程读取。
// 客户端收到的是源状态方块，同一份缓存在客户端只是“这里是幻象”的标记。
public final class IllusionService {
    public static final IllusionService INSTANCE = new IllusionService();
    private IllusionService() {}
    public boolean isIllusionState(BlockState state) { return isIllusion(state); }
    public BlockState source(BlockGetter world, BlockPos pos) { return autumnIllusionSource(world,pos); }
    public boolean place(Level level, BlockPos pos, BlockState source) { return autumnIllusionPlace(level,pos,source); }
    public static boolean isIllusion(BlockBehaviour.BlockStateBase state) { return state.getBlock() == illusionBlock; }
    private static volatile Block illusionBlock;
    private static Block autumnIllusionBlock() { return illusionBlock; }
    private static ConcurrentMap<Integer, BlockState> autumnIllusionCache(ChunkAccess chunk) { return ((IllusionChunkAccess)chunk).autumnfloods$illusionCache(); }
    private static void autumnIllusionCache(ChunkAccess chunk, ConcurrentMap<Integer, BlockState> cache) { ((IllusionChunkAccess)chunk).autumnfloods$illusionCache(cache); }
    private static String autumnIllusionKey() {
        return "autumnIllusionSource";
    }

    static BlockState illusionState() { return illusionBlock.defaultBlockState(); }
    public static boolean isIllusionType(BlockEntityType<?> type) { return type.isValid(illusionState()); }

    static Block bind(Block block) {
        illusionBlock = block;
        return block;
    }

    // 天光扫描传区块内坐标，光照传播和碰撞传世界坐标。
    private static int autumnIllusionLocalPos(BlockPos pos) {
        return localPos(pos.getX(), pos.getY(), pos.getZ());
    }

    private static ChunkAccess autumnIllusionChunk(ChunkAccess chunk) {
        return chunk instanceof ImposterProtoChunk imposter ? imposter.getWrapped() : chunk;
    }

    private static void autumnIllusionRemember(ChunkAccess chunk, BlockPos pos, BlockState source) {
        chunk = autumnIllusionChunk(chunk);
        var cache = autumnIllusionCache(chunk);
        if (source == null) {
            if (cache != null && cache.remove(autumnIllusionLocalPos(pos)) != null) IllusionNetwork.changed(chunk, pos, null);
            return;
        }
        if (cache == null) {
            synchronized (chunk) {
                cache = autumnIllusionCache(chunk);
                if (cache == null) {
                    cache = new ConcurrentHashMap<>();
                    autumnIllusionCache(chunk, cache);
                }
            }
        }
        if (cache.put(autumnIllusionLocalPos(pos), source) != source) IllusionNetwork.changed(chunk, pos, source);
    }

    static ConcurrentMap<Integer, BlockState> cacheOf(ChunkAccess chunk) { return autumnIllusionCache(chunk); }
    static int localPos(int x, int y, int z) { return (y << 8) | ((z & 15) << 4) | (x & 15); }
    // 客户端登记与撤销标记。
    public static void mark(ChunkAccess chunk, BlockPos pos, BlockState source) { autumnIllusionRemember(chunk, pos, source); }
    // 只有方块仍是登记时的源状态才算幻象：客户端预测破坏后标记留着但不生效，回滚后照常生效。服务端区块里是幻化方块，恒为否。
    public static boolean marked(ChunkAccess chunk, BlockPos pos, BlockState state) {
        var cache = autumnIllusionCache(chunk);
        return cache != null && cache.get(autumnIllusionLocalPos(pos)) == state;
    }

    public static BlockState autumnIllusionSource(BlockGetter world, BlockPos pos) {
        ChunkAccess chunk;
        if (world instanceof ChunkAccess access) {
            chunk = access;
        } else if (world instanceof Level level) {
            var current = level.getChunkForCollisions(pos.getX() >> 4, pos.getZ() >> 4);
            if (!(current instanceof ChunkAccess access)) return null;
            chunk = access;
        } else {
            var entity = world == null ? null : world.getBlockEntity(pos);
            return entity instanceof IllusionBlockEntity js ? js.source : null;
        }
        // 光照线程只查并发缓存，既不从 NBT 解码，也不创建方块实体。
        var cache = autumnIllusionCache(autumnIllusionChunk(chunk));
        return cache == null ? null : cache.get(autumnIllusionLocalPos(pos));
    }

    public static VoxelShape autumnIllusionLightFace(BlockGetter world, BlockPos pos, Direction face) {
        var source = autumnIllusionSource(world, pos);
        if (source == null || !source.canOcclude() || !source.useShapeForLightOcclusion()) return Shapes.empty();
        return source.getFaceOcclusionShape(world, pos, face);
    }

    private static BlockState autumnIllusionRead(CompoundTag data) {
        if (!data.contains(autumnIllusionKey(), 10)) return null;
        var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),
                data.getCompound(autumnIllusionKey()));
        return state.isAir() || state.getBlock() == autumnIllusionBlock() ? null : state;
    }

    // 被搬运的方块实体数据里带的幻象源状态；不是幻象为 null。
    public static BlockState movedSource(CompoundTag moved) { return autumnIllusionRead(moved.getCompound("data")); }

    public static void autumnIllusionPending(ChunkAccess chunk, CompoundTag tag) {
        if (!tag.contains("data", 10)) return;
        var data = tag.getCompound("data");
        if (data.contains(autumnIllusionKey(), 10)) {
            autumnIllusionRemember(chunk, BlockEntity.getPosFromTag(tag), autumnIllusionRead(data));
        }
    }

    public static void autumnIllusionForget(ChunkAccess chunk, BlockPos pos) {
        autumnIllusionRemember(chunk, pos, null);
    }

    public static void autumnIllusionClear(ChunkAccess chunk) {
        autumnIllusionCache(chunk, null);
    }

    public static void autumnIllusionCopyCache(ChunkAccess chunk, ChunkAccess proto) {
        var cache = autumnIllusionCache(proto);
        if (cache != null) {
            var current = autumnIllusionCache(chunk);
            var combined = new ConcurrentHashMap<>(cache);
            if (current != null) combined.putAll(current);
            autumnIllusionCache(chunk, combined);
        }
    }

    private static void autumnIllusionRefresh(Level level, LevelChunk chunk, BlockPos pos) {
        chunk.getSkyLightSources().update(chunk, pos.getX() & 15, pos.getY(), pos.getZ() & 15);
        level.getLightEngine().checkBlock(pos);
    }

    public static void autumnIllusionAttach(LevelChunk chunk, BlockEntity entity) {
        if (!(entity instanceof IllusionBlockEntity js) || entity.getBlockState().getBlock() != autumnIllusionBlock()) return;
        var pos = entity.getBlockPos();
        if (chunk.getBlockState(pos).getBlock() != autumnIllusionBlock()) return;
        js.owner = chunk;
        var source = js.source;
        if (source == null) return;
        autumnIllusionRemember(chunk, pos, source);
        autumnIllusionRefresh(entity.getLevel(), chunk, pos);
    }

    public static void autumnIllusionLoaded(IllusionBlockEntity entity) {
        var state = entity.getBlockState();
        if (state.getBlock() != autumnIllusionBlock()) return;
        var previous = entity.source;
        var source = autumnIllusionRead(entity.data);
        if (previous == source) return;
        entity.source = source;
        var chunk = entity.owner;
        if (chunk == null) return;
        var level = entity.getLevel();
        var pos = entity.getBlockPos();
        autumnIllusionRemember(chunk, pos, source);
        autumnIllusionRefresh(level, chunk, pos);
    }

    public static boolean autumnIllusionPlace(Level level, BlockPos pos, BlockState source) {
        var chunk = level.getChunkAt(pos);
        var illusion = autumnIllusionBlock().defaultBlockState();
        var previous = autumnIllusionSource(chunk, pos);
        // 放置时的天光和红石邻居更新都要先读到源状态。
        autumnIllusionRemember(chunk, pos, source);
        if (!level.setBlock(pos, illusion, 3)) {
            // 原地已是幻象时也走到这里，保住原来的外形。
            autumnIllusionRemember(chunk, pos, previous);
            return false;
        }
        var entity = (IllusionBlockEntity) level.getBlockEntity(pos);
        entity.data.put(autumnIllusionKey(), NbtUtils.writeBlockState(source));
        entity.source = source;
        entity.sync();
        return true;
    }
}
