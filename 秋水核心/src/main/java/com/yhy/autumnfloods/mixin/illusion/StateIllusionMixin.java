package com.yhy.autumnfloods.mixin.illusion;
import com.yhy.autumnfloods.illusion.IllusionService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class StateIllusionMixin {
    @Inject(method="getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$getShape(BlockGetter world,BlockPos pos,CollisionContext context,CallbackInfoReturnable<VoxelShape> cir) {
        if(!IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))return;
        var source=IllusionService.autumnIllusionSource(world,pos);
        cir.setReturnValue(source==null?Shapes.empty():source.getShape(world,pos,context));
    }
    @Inject(method="getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$getCollisionShape(BlockGetter world,BlockPos pos,CollisionContext context,CallbackInfoReturnable<VoxelShape> cir) {
        if(!IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))return;
        var source=IllusionService.autumnIllusionSource(world,pos);
        cir.setReturnValue(source==null?Shapes.empty():source.getCollisionShape(world,pos,context));
    }
    @Inject(method="getVisualShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$getVisualShape(BlockGetter world,BlockPos pos,CollisionContext context,CallbackInfoReturnable<VoxelShape> cir) {
        if(!IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))return;
        var source=IllusionService.autumnIllusionSource(world,pos);
        cir.setReturnValue(source==null?Shapes.empty():source.getVisualShape(world,pos,context));
    }
    @Inject(method="getInteractionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$getInteractionShape(BlockGetter world,BlockPos pos,CallbackInfoReturnable<VoxelShape> cir) {
        if(!IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))return;
        var source=IllusionService.autumnIllusionSource(world,pos);
        cir.setReturnValue(source==null?Shapes.empty():source.getInteractionShape(world,pos));
    }
    @Inject(method="getOcclusionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$getOcclusionShape(BlockGetter world,BlockPos pos,CallbackInfoReturnable<VoxelShape> cir) {
        if(!IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))return;
        var source=IllusionService.autumnIllusionSource(world,pos);
        cir.setReturnValue(source==null?Shapes.empty():source.getOcclusionShape(world,pos));
    }
    @Inject(method="getLightBlock(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)I",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$getLightBlock(BlockGetter world,BlockPos pos,CallbackInfoReturnable<Integer> cir) {
        if(!IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))return;
        var source=IllusionService.autumnIllusionSource(world,pos);
        cir.setReturnValue(source==null?0:source.getLightBlock(world,pos));
    }
    @Inject(method="propagatesSkylightDown(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$propagatesSkylightDown(BlockGetter world,BlockPos pos,CallbackInfoReturnable<Boolean> cir) {
        if(!IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))return;
        var source=IllusionService.autumnIllusionSource(world,pos);
        cir.setReturnValue(source==null?true:source.propagatesSkylightDown(world,pos));
    }
    @Inject(method="isRedstoneConductor(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$isRedstoneConductor(BlockGetter world,BlockPos pos,CallbackInfoReturnable<Boolean> cir) {
        if(!IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))return;
        var source=IllusionService.autumnIllusionSource(world,pos);
        if(source!=null)cir.setReturnValue(source.isRedstoneConductor(world,pos));
    }
    @Inject(method="isSuffocating(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$isSuffocating(BlockGetter world,BlockPos pos,CallbackInfoReturnable<Boolean> cir) {
        if(!IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))return;
        var source=IllusionService.autumnIllusionSource(world,pos);
        if(source!=null)cir.setReturnValue(source.isSuffocating(world,pos));
    }
    @Inject(method="isViewBlocking(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$isViewBlocking(BlockGetter world,BlockPos pos,CallbackInfoReturnable<Boolean> cir) {
        if(!IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))return;
        var source=IllusionService.autumnIllusionSource(world,pos);
        if(source!=null)cir.setReturnValue(source.isViewBlocking(world,pos));
    }
    @Inject(method="getDestroySpeed(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$getDestroySpeed(BlockGetter world,BlockPos pos,CallbackInfoReturnable<Float> cir) {
        if(!IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))return;
        var source=IllusionService.autumnIllusionSource(world,pos);
        if(source!=null)cir.setReturnValue(source.getDestroySpeed(world,pos));
    }
    @Inject(method="useShapeForLightOcclusion",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$lightShape(CallbackInfoReturnable<Boolean> cir) {
        if(IllusionService.isIllusion((BlockBehaviour.BlockStateBase)(Object)this))cir.setReturnValue(true);
    }
}
