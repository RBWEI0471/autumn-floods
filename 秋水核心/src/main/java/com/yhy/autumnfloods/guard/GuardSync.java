package com.yhy.autumnfloods.guard;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;

public final class GuardSync {
    private record Stamp(int version,String dimension,int x,int z,int distance) {}
    private static final Map<UUID,Stamp> sent=new HashMap<>();
    private static int ticks;
    private GuardSync() {}
    public static void tick(MinecraftServer server) {
        boolean force=++ticks%200==0;int version=GuardService.data(server).getInt("guard_version");
        var regions=GuardRegions.get(server);int distance=server.getPlayerList().getViewDistance();
        for(var player:server.getPlayerList().getPlayers()) {
            String dimension=player.level().dimension().location().toString();var pos=player.blockPosition();
            var stamp=new Stamp(version,dimension,pos.getX()>>4,pos.getZ()>>4,distance);
            if(!force&&stamp.equals(sent.get(player.getUUID())))continue;
            var reset=new CompoundTag();reset.putBoolean("reset",true);GuardNetwork.send(player,reset);
            for(var r:regions)if(r.nearby(dimension,stamp.x(),stamp.z(),distance)) {
                var tag=new CompoundTag();tag.putString("dim",r.dimension());
                tag.putDouble("x0",r.minX());tag.putDouble("y0",r.minY());tag.putDouble("z0",r.minZ());
                tag.putDouble("x1",(double)r.maxX()+1);tag.putDouble("y1",(double)r.maxY()+1);tag.putDouble("z1",(double)r.maxZ()+1);
                tag.putFloat("r",0.72f);tag.putFloat("g",0.60f);tag.putFloat("b",1.0f);GuardNetwork.send(player,tag);
            }
            sent.put(player.getUUID(),stamp);
        }
    }
    public static void forget(UUID uuid){sent.remove(uuid);}
    public static void clear(){sent.clear();ticks=0;}
}
