package com.yhy.autumnfloods.observe;

import com.yhy.autumnfloods.AutumnFloods;
import com.yhy.autumnfloods.mixin.observe.EntityManagerObserveAccess;
import com.yhy.autumnfloods.mixin.observe.ServerLevelObserveAccess;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.world.ForgeChunkManager;

/** 区块的临时运行、永久强加载与运行程度查询。区块用区块坐标表示。 */
public final class ObserveService {
    public static final ObserveService INSTANCE = new ObserveService();
    /** 临时票的超时，重复申请重新计时。 */
    private static final int HOLD_TICKS = 20;
    private static final TicketType<ChunkPos> HOLD =
            TicketType.create("autumnfloods:observe", Comparator.comparingLong(ChunkPos::toLong), HOLD_TICKS);

    private ObserveService() {}

    /** 让区块实体运行并强制运行（刷怪、随机刻照常）20 tick；返回时区块里的实体已读完、可以操作。 */
    public void hold(ServerLevel level, int x, int z) {
        var pos = new ChunkPos(x, z);
        // 距离 2 对应票等级 31，即本区块实体运行。
        level.getChunkSource().addRegionTicket(HOLD, pos, 2, pos, true);
        awaitEntities(level, x, z);
    }

    /** 按 owner 归属永久强加载，重启后有效；返回时实体已读完。已经是时返回 false。 */
    public boolean force(ServerLevel level, UUID owner, int x, int z) {
        var data = ObserveData.get(level.getServer());
        if (!data.add(owner, level.dimension().location(), ChunkPos.asLong(x, z))) return false;
        ForgeChunkManager.forceChunk(level, AutumnFloods.ID, owner, x, z, true, true);
        awaitEntities(level, x, z);
        return true;
    }

    /** 实体从磁盘异步读取，原版要等到之后的 tick 才放进世界；这里就地等完。 */
    private void awaitEntities(ServerLevel level, int x, int z) {
        level.getChunk(x, z);
        long key = ChunkPos.asLong(x, z);
        if (level.areEntitiesLoaded(key)) return;
        var entities = (EntityManagerObserveAccess) ((ServerLevelObserveAccess) level).autumnfloods$entityManager();
        // 照原版保存全部实体时的做法就地读盘：flush 等完磁盘读取并当场跑完解码，不碰服务端任务队列。
        // 实体文件读取出错时原版会一直停在读取中，超时放弃以免卡死服务端。
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!level.areEntitiesLoaded(key) && System.nanoTime() < deadline) {
            // 一次跑完积压的区块任务，区块可访问后才会发起实体读取。
            for (int i = 0; i < 10000 && level.getChunkSource().pollTask(); i++) {}
            entities.autumnfloods$storage().flush(false);
            entities.autumnfloods$processPendingLoads();
            Thread.onSpinWait();
        }
    }

    /** 只撤销 owner 自己的，原本没有时返回 false。 */
    public boolean release(ServerLevel level, UUID owner, int x, int z) {
        var data = ObserveData.get(level.getServer());
        if (!data.remove(owner, level.dimension().location(), ChunkPos.asLong(x, z))) return false;
        ForgeChunkManager.forceChunk(level, AutumnFloods.ID, owner, x, z, false, true);
        return true;
    }

    public boolean isForced(ServerLevel level, UUID owner, int x, int z) {
        return ObserveData.get(level.getServer()).contains(owner, level.dimension().location(), ChunkPos.asLong(x, z));
    }

    /** owner 在该维度永久强加载的区块。 */
    public List<ChunkPos> list(ServerLevel level, UUID owner) {
        var chunks = new ArrayList<ChunkPos>();
        for (long chunk : ObserveData.get(level.getServer()).chunks(owner, level.dimension().location()))
            chunks.add(new ChunkPos(chunk));
        return chunks;
    }

    /** owner 在所有维度合计的数量。 */
    public int count(ServerLevel level, UUID owner) {
        return ObserveData.get(level.getServer()).count(owner);
    }

    /** 0 未加载，1 已加载未运行，2 方块运行，3 实体运行。查询不加载区块。 */
    public int status(ServerLevel level, int x, int z) {
        if (level.getChunkSource().getChunkNow(x, z) == null) return 0;
        var pos = new BlockPos(x << 4, 0, z << 4);
        if (level.isPositionEntityTicking(pos)) return 3;
        return level.shouldTickBlocksAt(ChunkPos.asLong(x, z)) ? 2 : 1;
    }
}
