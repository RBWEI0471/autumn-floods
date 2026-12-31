package com.yhy.autumnfloods.illusion;

import com.yhy.autumnfloods.mixin.illusion.SectionBlocksPacketAccess;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

// 发给客户端的方块状态把幻化方块换成源状态；只改发出去的内容，服务端区块不动。
public final class IllusionPackets {
    private IllusionPackets() {}

    public static Packet<?> outgoing(Level level, Packet<?> packet) {
        if (packet instanceof ClientboundBlockUpdatePacket update) {
            if (!IllusionService.isIllusion(update.getBlockState())) return packet;
            var source = IllusionService.autumnIllusionSource(level, update.getPos());
            return source == null ? packet : new ClientboundBlockUpdatePacket(update.getPos(), source);
        }
        if (packet instanceof ClientboundSectionBlocksUpdatePacket) {
            // 群发时各玩家共用同一个包对象，原地换掉即可。
            var access = (SectionBlocksPacketAccess) packet;
            var states = access.autumnfloods$states();
            for (int i = 0; i < states.length; i++) {
                if (!IllusionService.isIllusion(states[i])) continue;
                var pos = access.autumnfloods$section().relativeToBlockPos(access.autumnfloods$positions()[i]);
                var source = IllusionService.autumnIllusionSource(level, pos);
                if (source != null) states[i] = source;
            }
        }
        return packet;
    }

    // 原版 copy() 的调色板仍挂着原容器的扩容回调，往副本里添状态会改坏服务端区段；按网络写法读进新容器。
    private static PalettedContainer<BlockState> detach(PalettedContainer<BlockState> states) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer(states.getSerializedSize()));
        states.write(buffer);
        var copy = new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY, Blocks.AIR.defaultBlockState(), PalettedContainer.Strategy.SECTION_STATES);
        copy.read(buffer);
        return copy;
    }

    // 只复制含幻象的区段，其余原样返回。
    @SuppressWarnings("unchecked")
    public static LevelChunkSection[] sections(LevelChunk chunk, LevelChunkSection[] sections) {
        var cache = IllusionService.cacheOf(chunk);
        if (cache == null || cache.isEmpty()) return sections;
        var copies = new PalettedContainer[sections.length];
        var pos = new BlockPos.MutableBlockPos();
        for (var entry : cache.entrySet()) {
            int key = entry.getKey(), x = key & 15, z = (key >> 4) & 15, y = key >> 8;
            int index = chunk.getSectionIndex(y);
            if (index < 0 || index >= sections.length || !IllusionService.isIllusion(sections[index].getBlockState(x, y & 15, z))) continue;
            if (copies[index] == null) copies[index] = detach(sections[index].getStates());
            ((PalettedContainer<BlockState>) copies[index]).getAndSetUnchecked(x, y & 15, z, entry.getValue());
        }
        var result = sections;
        for (int i = 0; i < sections.length; i++) {
            if (copies[i] == null) continue;
            if (result == sections) result = sections.clone();
            result[i] = new LevelChunkSection((PalettedContainer<BlockState>) copies[i], sections[i].getBiomes());
        }
        return result;
    }
}
