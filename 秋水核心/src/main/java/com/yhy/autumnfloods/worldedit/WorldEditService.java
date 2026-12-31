package com.yhy.autumnfloods.worldedit;

import com.yhy.autumnfloods.guard.GuardService;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import ram.talia.hexal.api.mediafieditems.MediafiedItemManager;
import ram.talia.hexal.common.blocks.entity.BlockEntityMediafiedStorage;

public final class WorldEditService {
    public static final WorldEditService INSTANCE=new WorldEditService();
    private WorldEditService() {}
    public int[] preview(Level level,BlockPos min,BlockPos max,BlockPos offset,String[] ids,boolean include) {
        return scan(level,min,max,offset,ids,include,false,true);
    }
    public int[] move(Level level,BlockPos min,BlockPos max,BlockPos offset,String[] ids,boolean include) {
        return scan(level,min,max,offset,ids,include,false,false);
    }
    /** keepUnmatched 为真时不匹配过滤的方块原地保留；为假时清除。 */
    public int[] preview(Level level,BlockPos min,BlockPos max,BlockPos offset,String[] ids,boolean include,boolean keepUnmatched) {
        return scan(level,min,max,offset,ids,include,keepUnmatched,true);
    }
    public int[] move(Level level,BlockPos min,BlockPos max,BlockPos offset,String[] ids,boolean include,boolean keepUnmatched) {
        return scan(level,min,max,offset,ids,include,keepUnmatched,false);
    }
    private int[] scan(Level level,BlockPos min,BlockPos max,BlockPos offset,String[] ids,boolean include,boolean keepUnmatched,boolean preview) {
        if(level.isClientSide)return new int[2];
        int dx=offset.getX(),dy=offset.getY(),dz=offset.getZ();
        if(dx==0&&dy==0&&dz==0)return new int[2];
        int minX=min.getX(),minY=min.getY(),minZ=min.getZ(),maxX=max.getX(),maxY=max.getY(),maxZ=max.getZ();
        int width=maxX-minX+1,height=maxY-minY+1,depth=maxZ-minZ+1;
        var filter=new HashSet<>(Arrays.asList(ids));var changes=new LinkedHashMap<BlockPos,BlockState>();
        var source=new BlockPos.MutableBlockPos();var destination=new BlockPos.MutableBlockPos();
        var air=Blocks.AIR.defaultBlockState();int moved=0,removed=0;
        // 先处理偏移方向的远端；预检只记录已清空的源格来模拟重叠搬运。
        for(int ix=0;ix<width;ix++) {
            int x=dx>0?maxX-ix:minX+ix;
            for(int iy=0;iy<height;iy++) {
                int y=dy>0?maxY-iy:minY+iy;
                for(int iz=0;iz<depth;iz++) {
                    int z=dz>0?maxZ-iz:minZ+iz;source.set(x,y,z);
                    var state=level.getBlockState(source);
                    if(state.isAir()||GuardService.INSTANCE.blocksChange(level,source,state,air))continue;
                    boolean move=filter.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString())==include;
                    if(!move&&keepUnmatched)continue;
                    BlockState previous=null;
                    if(move) {
                        int tx=x+dx,ty=y+dy,tz=z+dz;destination.set(tx,ty,tz);
                        if(!level.isInWorldBounds(destination))continue;
                        previous=preview&&changes.containsKey(destination)?air:level.getBlockState(destination);
                        if(!previous.isAir()&&tx>=minX&&tx<=maxX&&ty>=minY&&ty<=maxY&&tz>=minZ&&tz<=maxZ)continue;
                        if(previous==state||GuardService.INSTANCE.blocksChange(level,destination,previous,state))continue;
                    }
                    if(preview) {
                        if(move)moved++;else removed++;
                        changes.put(source.immutable(),state);continue;
                    }
                    var entity=state.hasBlockEntity()?level.getBlockEntity(source):null;
                    var contents=move&&entity!=null?entity.saveWithFullMetadata():null;
                    // 摘除 BE 防止容器重复掉落；失败只恢复当前格，不把整批变成事务。
                    if(entity!=null)level.removeBlockEntity(source);
                    if(!level.setBlock(source,air,16)) {
                        if(entity!=null)level.setBlockEntity(entity);
                        continue;
                    }
                    // 物元管理器仍弱引用旧对象，不注销的话还能从里面再取一份；新枢纽下一刻自行登记。
                    if(entity instanceof BlockEntityMediafiedStorage storage)MediafiedItemManager.removeStorage(storage.getUuid());
                    if(!move) {changes.putIfAbsent(source.immutable(),state);removed++;continue;}
                    if(!level.setBlock(destination,state,16)) {
                        level.setBlock(source,state,16);if(entity!=null)level.setBlockEntity(entity);
                        // 旧枢纽自认已登记过，不会再自行登记。
                        if(entity instanceof BlockEntityMediafiedStorage storage)MediafiedItemManager.addStorage(storage.getUuid(),storage);
                        continue;
                    }
                    if(contents!=null) {
                        var target=level.getBlockEntity(destination);
                        if(target!=null){target.load(contents);target.setChanged();}
                    }
                    changes.putIfAbsent(source.immutable(),state);changes.putIfAbsent(destination.immutable(),previous);moved++;
                }
            }
        }
        if(!preview)for(var change:changes.entrySet()) {
            var pos=change.getKey();var before=change.getValue();var after=level.getBlockState(pos);
            if(before!=after)level.markAndNotifyBlock(pos,level.getChunkAt(pos),before,after,3,512);
        }
        return new int[]{moved,removed};
    }
}
