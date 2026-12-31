package com.yhy.autumnfloods.mixin.illusion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Pair;
import com.yhy.autumnfloods.illusion.IllusionPackets;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
// 算长度和写内容必须看到同一批区段：算长度时生成，写内容时直接取用。其他模组单独调用写内容时现生成。
@Mixin(ClientboundLevelChunkPacketData.class)
public abstract class ChunkDataIllusionMixin {
    @Unique private static final ThreadLocal<Pair<LevelChunk,LevelChunkSection[]>> autumnfloods$sized=new ThreadLocal<>();
    @WrapOperation(method="calculateChunkSize",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/chunk/LevelChunk;getSections()[Lnet/minecraft/world/level/chunk/LevelChunkSection;"))
    private static LevelChunkSection[] autumnfloods$size(LevelChunk chunk,Operation<LevelChunkSection[]> original){
        var sections=original.call(chunk);
        var source=IllusionPackets.sections(chunk,sections);
        if(source!=sections)autumnfloods$sized.set(Pair.of(chunk,source));
        else autumnfloods$sized.remove();
        return source;
    }
    @WrapOperation(method="extractChunkData",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/chunk/LevelChunk;getSections()[Lnet/minecraft/world/level/chunk/LevelChunkSection;"))
    private static LevelChunkSection[] autumnfloods$write(LevelChunk chunk,Operation<LevelChunkSection[]> original){
        var sized=autumnfloods$sized.get();
        if(sized==null||sized.getFirst()!=chunk)return IllusionPackets.sections(chunk,original.call(chunk));
        autumnfloods$sized.remove();
        return sized.getSecond();
    }
}
