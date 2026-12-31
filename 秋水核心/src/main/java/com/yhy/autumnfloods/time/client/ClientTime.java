package com.yhy.autumnfloods.time.client;

import com.yhy.autumnfloods.time.*;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

public final class ClientTime {
    private static boolean soundPaused;
    private ClientTime(){}
    public static void receive(TimeNetwork.Snapshot packet){
        var world=Minecraft.getInstance().level;
        if(world==null||!world.dimension().location().toString().equals(packet.dimension()))return;
        TimeState state=TimeHooks.state(world);
        if(packet.revision()<state.lastClientRevision)return;
        state.lastClientRevision=packet.revision();
        if(packet.active()){
            long now=System.nanoTime();
            state.caster=packet.caster().isEmpty()?null:UUID.fromString(packet.caster());
            long remaining=packet.remaining();
            state.deadlineNanos=remaining<0||remaining>=(Long.MAX_VALUE-Math.max(0L,now))/1000000L?Long.MAX_VALUE:now+remaining*1000000L;
            state.startedNanos=now;
        }else{
            state.releaseTime();state.startedNanos=0;state.deadlineNanos=0;state.caster=null;
        }
        // 时停中客户端 tickTime 已拦下，写一次就不会走动。
        world.setGameTime(packet.game());world.setDayTime(packet.day());
        long now=System.nanoTime();
        for(var player:world.players()){
            String id=player.getUUID().toString();
            if(!packet.rates().contains(id))continue;
            var rate=packet.rates().getCompound(id);
            TimeHooks.actor(player).setReserve(rate.getDouble("speed"),rate.getBoolean("falling"),now);
        }
        state.setCasterActor();updateSound();
    }
    public static void tick(){var world=Minecraft.getInstance().level;if(world!=null)TimeHooks.state(world).beginTick();updateSound();}
    public static boolean stopped(){var world=Minecraft.getInstance().level;return world!=null&&TimeHooks.stopped(world);}
    public static float renderPartial(float value){return stopped()?0:value;}
    public static float actorPartial(float value,Entity entity){return entity==null||TimeHooks.state(entity.level()).allowPlayerAction(entity)&&!stillParalyzed(entity)?value:0;}
    // 麻痹生物原地不动时不做插值，免得依赖实体 tick 的动画在两帧值之间来回。
    private static boolean stillParalyzed(Entity entity){return !(entity instanceof net.minecraft.world.entity.player.Player)&&com.yhy.autumnfloods.paralysis.ParalysisService.paralyzed(entity)&&entity.xo==entity.getX()&&entity.yo==entity.getY()&&entity.zo==entity.getZ();}
    public static float speed(){var mc=Minecraft.getInstance();return mc.level==null||mc.player==null?1:(float)TimeHooks.state(mc.level).actionSpeed(mc.player);}
    public static float usePartial(float value){var player=Minecraft.getInstance().player;return player==null||speed()>=1?value:(float)TimeHooks.actor(player).useCarry+value*speed();}
    public static int countdown(int decreased){var player=Minecraft.getInstance().player;return player==null||TimeState.counterStep(player)!=0?decreased:decreased+1;}
    public static void updateSound(){
        boolean stopped=stopped();if(stopped==soundPaused)return;soundPaused=stopped;
        var mc=Minecraft.getInstance();if(stopped)mc.getSoundManager().pause();else if(!mc.isPaused())mc.getSoundManager().resume();
    }
}
