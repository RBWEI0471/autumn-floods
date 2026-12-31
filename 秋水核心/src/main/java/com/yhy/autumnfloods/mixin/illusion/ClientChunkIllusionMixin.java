package com.yhy.autumnfloods.mixin.illusion;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.illusion.IllusionPrediction;
import com.yhy.autumnfloods.illusion.IllusionService;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LevelChunk.class)
public abstract class ClientChunkIllusionMixin {
    // 整区块包里的方块状态已是源状态，幻象坐标由同包的方块实体条目给出。
    @Inject(method="replaceWithPacketData",at=@At("HEAD"))
    private void autumnfloods$clear(CallbackInfo ci){IllusionService.autumnIllusionClear((LevelChunk)(Object)this);}
    @Inject(method="replaceWithPacketData",at=@At("RETURN"))
    private void autumnfloods$mark(FriendlyByteBuf buffer,CompoundTag heightmaps,Consumer<ClientboundLevelChunkPacketData.BlockEntityTagOutput> entries,CallbackInfo ci){
        var chunk=(LevelChunk)(Object)this;
        entries.accept((pos,type,tag)->{if(IllusionService.isIllusionType(type))IllusionService.mark(chunk,pos,chunk.getBlockState(pos));});
    }
    @ModifyReturnValue(method="getBlockState",at=@At("RETURN"))
    private BlockState autumnfloods$predictBlock(BlockState state,BlockPos pos){return IllusionPrediction.block((LevelChunk)(Object)this,pos,state);}
    @ModifyReturnValue(method="getFluidState(III)Lnet/minecraft/world/level/material/FluidState;",at=@At("RETURN"))
    private FluidState autumnfloods$predictFluid(FluidState fluid,int x,int y,int z){return IllusionPrediction.fluidHidden((LevelChunk)(Object)this,x,y,z)?Fluids.EMPTY.defaultFluidState():fluid;}
    // 预测中读到幻化方块时，不在客户端给它补建方块实体。
    @WrapMethod(method="getBlockEntity(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/chunk/LevelChunk$EntityCreationType;)Lnet/minecraft/world/level/block/entity/BlockEntity;")
    private BlockEntity autumnfloods$predictEntity(BlockPos pos,LevelChunk.EntityCreationType creation,Operation<BlockEntity> original){
        return IllusionPrediction.hidden((LevelChunk)(Object)this,pos)?null:original.call(pos,creation);
    }
}
