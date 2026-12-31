package com.yhy.autumnfloods.time;

import com.yhy.autumnfloods.AutumnFloods;
import dev.latvian.mods.kubejs.bindings.event.ServerEvents;
import dev.latvian.mods.kubejs.script.ScriptType;
import dev.latvian.mods.kubejs.server.ServerEventJS;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=AutumnFloods.ID)
public final class TimeEvents {
    private static Long lastRevision;
    private static int syncTick;
    private static final Map<String,Boolean> rateSync=new HashMap<>();
    private TimeEvents(){}
    public static void register(){
        lastRevision=null;syncTick=0;rateSync.clear();
        // 沿用 KubeJS ServerEvents.tick 的位置，延迟任务与世界更新结束后发送快照。
        ServerEvents.TICK.listenJava(ScriptType.SERVER,null,event->{tick(((ServerEventJS)event).getServer());return null;});
    }
    private static void tick(MinecraftServer server){
        syncTick++;
        TimeState state=TimeHooks.state(server.overworld());
        boolean active=state.timeStopped();
        long revision=state.getRevision();
        boolean changed=lastRevision==null||lastRevision!=revision;
        for(var level:server.getAllLevels()){
            String key=level.dimension().location().toString();
            boolean slow=TimeHooks.state(level).hasSlowPlayers();
            if(changed||((active||slow||rateSync.getOrDefault(key,false))&&syncTick%10==0)){
                var packet=TimeNetwork.snapshot(level);
                level.players().forEach(player->TimeNetwork.send(player,packet));
                rateSync.put(key,slow);
            }
        }
        lastRevision=revision;
    }
    private static void releaseCaster(Player player){
        TimeState state=TimeHooks.state(player.level());
        if(state.timeStopped()&&player.getUUID().equals(state.getCaster()))state.releaseTime();
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event){
        TimeHooks.actor(event.getEntity()).loadReserve();
        if(event.getEntity() instanceof ServerPlayer player)TimeNetwork.send(player);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){releaseCaster(event.getEntity());TimeHooks.actor(event.getEntity()).saveReserve();}
    @SubscribeEvent public static void death(LivingDeathEvent event){if(event.getEntity() instanceof Player player)releaseCaster(player);}
    @SubscribeEvent public static void clone(PlayerEvent.Clone event){TimeHooks.actor(event.getEntity()).inheritReserve(event.getOriginal());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event){if(event.getEntity() instanceof ServerPlayer player)TimeNetwork.send(player);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){lastRevision=null;syncTick=0;rateSync.clear();}
}
