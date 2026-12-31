package com.yhy.autumnfloods.illusion;

import com.yhy.autumnfloods.AutumnFloods;
import com.yhy.autumnfloods.network.CoreNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

// 服务端幻象增减发给看得到该区块的客户端；整区块加载时的标记随区块包里的方块实体条目走，不经这里。
@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class IllusionNetwork {
    private IllusionNetwork() {}
    private static final int BATCH = 4096;
    // 一刻内的变化按区块合成一包，同一坐标以最后一次为准；值为 null 表示撤销。只在服务端线程读写。
    private static final Map<LevelChunk, Map<BlockPos, BlockState>> PENDING = new HashMap<>();
    private record Entry(BlockPos pos, BlockState source) {}
    private record Marks(List<Entry> entries) {}

    public static void register(SimpleChannel channel) {
        channel.messageBuilder(Marks.class, 1100, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeCollection(message.entries(), (out, entry) -> {
                    out.writeBlockPos(entry.pos());
                    out.writeVarInt(entry.source() == null ? 0 : Block.getId(entry.source()) + 1);
                }))
                .decoder(buffer -> new Marks(buffer.readList(in -> {
                    var pos = in.readBlockPos();
                    int id = in.readVarInt();
                    return new Entry(pos, id == 0 ? null : Block.stateById(id - 1));
                })))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.apply(message));
                    context.get().setPacketHandled(true);
                }).add();
    }

    static void changed(ChunkAccess chunk, BlockPos pos, BlockState source) {
        if (chunk instanceof LevelChunk full && full.getLevel() instanceof ServerLevel level && level.getServer().isSameThread())
            PENDING.computeIfAbsent(full, key -> new HashMap<>()).put(pos.immutable(), source);
    }

    @SubscribeEvent
    public static void flush(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        PENDING.forEach((chunk, changes) -> {
            var entries = new ArrayList<Entry>(changes.size());
            changes.forEach((pos, source) -> entries.add(new Entry(pos, source)));
            for (int from = 0; from < entries.size(); from += BATCH) {
                CoreNetwork.CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk),
                        new Marks(entries.subList(from, Math.min(from + BATCH, entries.size()))));
            }
        });
        PENDING.clear();
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        PENDING.clear();
    }

    private static final class Client {
        private static void apply(Marks message) {
            var level = Minecraft.getInstance().level;
            if (level == null) return;
            for (var entry : message.entries()) {
                var pos = entry.pos();
                var chunk = level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, false);
                if (chunk == null) continue;
                IllusionService.mark(chunk, pos, entry.source());
                // 方块更新可能先到而按源状态算过光，标记到了再查一次。
                level.getLightEngine().checkBlock(pos);
            }
        }
    }
}
