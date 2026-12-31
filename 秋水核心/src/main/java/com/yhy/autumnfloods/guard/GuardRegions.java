package com.yhy.autumnfloods.guard;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;

public final class GuardRegions {
    public record Region(String dimension,int minX,int minY,int minZ,int maxX,int maxY,int maxZ) {
        public boolean contains(String dimension,BlockPos pos) {
            return this.dimension.equals(dimension)&&pos.getX()>=minX&&pos.getX()<=maxX&&pos.getY()>=minY&&pos.getY()<=maxY&&pos.getZ()>=minZ&&pos.getZ()<=maxZ;
        }
        public boolean nearby(String dimension,int chunkX,int chunkZ,int distance) {
            return this.dimension.equals(dimension)&&(minX>>4)<=chunkX+distance&&(maxX>>4)>=chunkX-distance&&(minZ>>4)<=chunkZ+distance&&(maxZ>>4)>=chunkZ-distance;
        }
    }
    static Region read(CompoundTag tag) {
        return new Region(tag.getString("dimension"),tag.getInt("minX"),tag.getInt("minY"),tag.getInt("minZ"),tag.getInt("maxX"),tag.getInt("maxY"),tag.getInt("maxZ"));
    }
    private static MinecraftServer cachedServer;
    private static int cachedVersion=-1;
    private static List<Region> cached=List.of();
    private GuardRegions() {}
    public static List<Region> get(MinecraftServer server) {
        var data=GuardService.data(server);int version=data.getInt("guard_version");
        if(server!=cachedServer||version!=cachedVersion) {
            var list=data.getList("guard_regions",10);var regions=new ArrayList<Region>();
            for(int i=0;i<list.size();i++) {
                regions.add(read(list.getCompound(i)));
            }
            cachedServer=server;cachedVersion=version;cached=regions;
        }
        return cached;
    }
    public static void clear(){cachedServer=null;cachedVersion=-1;cached=List.of();}
}
