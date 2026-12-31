package com.yhy.autumnfloods.mixin.illusion;
import com.yhy.autumnfloods.illusion.IllusionService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LevelChunk.class)
public abstract class LevelChunkIllusionMixin {
    @Inject(method="<init>(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ProtoChunk;Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;)V",at=@At("RETURN"))
    private void autumnfloods$copy(ServerLevel level,ProtoChunk proto,LevelChunk.PostLoadProcessor processor,CallbackInfo ci){IllusionService.autumnIllusionCopyCache((LevelChunk)(Object)this,proto);}
    @Inject(method="setBlockEntity",at=@At("RETURN"))
    private void autumnfloods$attach(BlockEntity entity,CallbackInfo ci){IllusionService.autumnIllusionAttach((LevelChunk)(Object)this,entity);}
    @Inject(method="removeBlockEntity",at=@At("HEAD"))
    private void autumnfloods$forget(BlockPos pos,CallbackInfo ci){
        // 客户端的标记只跟服务端走：源状态自带的方块实体在预测中增删时不能丢标记。
        var chunk=(LevelChunk)(Object)this;
        if(!chunk.getLevel().isClientSide())IllusionService.autumnIllusionForget(chunk,pos);
    }
}
