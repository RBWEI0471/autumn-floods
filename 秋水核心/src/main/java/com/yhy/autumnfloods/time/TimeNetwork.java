package com.yhy.autumnfloods.time;

import com.yhy.autumnfloods.network.CoreNetwork;
import com.yhy.autumnfloods.time.client.ClientTime;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class TimeNetwork {
    private TimeNetwork(){}
    public record Snapshot(String dimension,boolean active,String caster,long remaining,long game,long day,long revision,CompoundTag rates){}
    public static void register(SimpleChannel channel){
        channel.messageBuilder(Snapshot.class,200,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{b.writeUtf(m.dimension());b.writeBoolean(m.active());b.writeUtf(m.caster());b.writeLong(m.remaining());b.writeLong(m.game());b.writeLong(m.day());b.writeLong(m.revision());b.writeNbt(m.rates());})
            .decoder(b->new Snapshot(b.readUtf(),b.readBoolean(),b.readUtf(),b.readLong(),b.readLong(),b.readLong(),b.readLong(),b.readNbt()))
            .consumerMainThread((m,c)->{DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ClientTime.receive(m));c.get().setPacketHandled(true);}).add();
    }
    public static Snapshot snapshot(Level level){
        TimeState state=TimeHooks.state(level);
        long remaining=state.remainingMillis();
        boolean active=state.timeStopped();
        var caster=state.getCaster();
        return new Snapshot(level.dimension().location().toString(),active,caster==null?"":caster.toString(),remaining,level.getGameTime(),level.getDayTime(),state.getRevision(),state.ratesSnapshot());
    }
    public static void send(ServerPlayer player){send(player,snapshot(player.level()));}
    public static void send(ServerPlayer player,Snapshot packet){CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(()->player),packet);}
}
