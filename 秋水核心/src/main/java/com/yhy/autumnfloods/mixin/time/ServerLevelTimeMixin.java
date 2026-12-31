package com.yhy.autumnfloods.mixin.time;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.time.*;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.raid.Raids;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelTicks;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelTimeMixin {
    @Unique private TimeState autumnfloods$time() { return TimeHooks.state((ServerLevel)(Object)this); }
    @Inject(method="tick",at=@At("HEAD"))
    private void autumnfloods$begin(BooleanSupplier time,CallbackInfo ci) { autumnfloods$time().beginTick(); }
    @Inject(method={"tickTime","advanceWeatherCycle","runBlockEvents"},at=@At("HEAD"),cancellable=true,require=3)
    private void autumnfloods$freeze(CallbackInfo ci) { if(autumnfloods$time().timeStopped()) ci.cancel(); }
    @Inject(method="tickCustomSpawners",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$spawners(boolean hostile,boolean friendly,CallbackInfo ci) { if(autumnfloods$time().timeStopped())ci.cancel(); }
    @Inject(method="tickChunk",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$chunk(LevelChunk chunk,int speed,CallbackInfo ci) { if(autumnfloods$time().timeStopped())ci.cancel(); }
    @Inject(method="tickNonPassenger",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$entity(Entity entity,CallbackInfo ci) { if(!autumnfloods$time().allowPlayerAction(entity))ci.cancel(); }
    @Inject(method="tickPassenger",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$passenger(Entity vehicle,Entity passenger,CallbackInfo ci) { if(!autumnfloods$time().allowPlayerAction(passenger))ci.cancel(); }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/server/players/SleepStatus;areEnoughSleeping(I)Z"))
    private boolean autumnfloods$sleep(SleepStatus sleep,int percent,Operation<Boolean> original) {return !autumnfloods$time().timeStopped()&&original.call(sleep,percent);}
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/server/players/SleepStatus;areEnoughDeepSleeping(ILjava/util/List;)Z"))
    private boolean autumnfloods$deepSleep(SleepStatus sleep,int percent,List<ServerPlayer> players,Operation<Boolean> original) {return !autumnfloods$time().timeStopped()&&original.call(sleep,percent,players);}
    @WrapWithCondition(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/ticks/LevelTicks;tick(JILjava/util/function/BiConsumer;)V"),require=2)
    private <T> boolean autumnfloods$scheduled(LevelTicks<T> ticks,long now,int max,BiConsumer<BlockPos,T> action) {return !autumnfloods$time().timeStopped();}
    @WrapWithCondition(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/raid/Raids;tick()V"))
    private boolean autumnfloods$raids(Raids raids) {return !autumnfloods$time().timeStopped();}
    @WrapWithCondition(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/dimension/end/EndDragonFight;tick()V"))
    private boolean autumnfloods$dragon(EndDragonFight fight) {return !autumnfloods$time().timeStopped();}
    @Inject(method="gameEvent",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$gameEvent(GameEvent event,Vec3 pos,GameEvent.Context context,CallbackInfo ci) {if(autumnfloods$time().deferGameEvent(event,pos,context))ci.cancel();}
    @Inject(method="updateNeighborsAt",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$neighbors(BlockPos pos,Block block,CallbackInfo ci) {if(autumnfloods$time().deferNeighbor(0,null,pos,block,null,null,false))ci.cancel();}
    @Inject(method="updateNeighborsAtExceptFromFacing",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$except(BlockPos pos,Block block,Direction direction,CallbackInfo ci) {if(autumnfloods$time().deferNeighbor(1,null,pos,block,null,direction,false))ci.cancel();}
    @Inject(method="neighborChanged(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/BlockPos;)V",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$neighbor(BlockPos pos,Block block,BlockPos from,CallbackInfo ci) {if(autumnfloods$time().deferNeighbor(2,null,pos,block,from,null,false))ci.cancel();}
    @Inject(method="neighborChanged(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/BlockPos;Z)V",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$neighborState(BlockState state,BlockPos pos,Block block,BlockPos from,boolean moving,CallbackInfo ci) {if(autumnfloods$time().deferNeighbor(3,state,pos,block,from,null,moving))ci.cancel();}
}
