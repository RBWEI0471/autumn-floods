package com.yhy.autumnfloods.guard;

import java.util.function.Supplier;
import dev.latvian.mods.kubejs.core.MinecraftServerKJS;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class GuardService {
    public static final GuardService INSTANCE = new GuardService();
    private GuardService() {}
    public static GuardState state(Level level) { return ((GuardAccess) level).autumnfloods$guard(); }
    public static boolean has(Level level) { return state(level).hasRegions(level); }
    public static boolean guarded(Level level, BlockPos pos) { return state(level).contains(level,pos); }
    public boolean isGuarded(Level level, BlockPos pos) { return guarded(level,pos); }
    public boolean blocksChange(Level level, BlockPos pos, BlockState before, BlockState after) {
        return GuardState.disallows(before,after) && guarded(level,pos);
    }
    public static CompoundTag data(MinecraftServer server) { return ((MinecraftServerKJS)server).kjs$getPersistentData(); }
    private static boolean same(CompoundTag tag, Level level, BlockPos min, BlockPos max) {
        return tag.getString("dimension").equals(level.dimension().location().toString())
                && tag.getInt("minX")==min.getX() && tag.getInt("minY")==min.getY() && tag.getInt("minZ")==min.getZ()
                && tag.getInt("maxX")==max.getX() && tag.getInt("maxY")==max.getY() && tag.getInt("maxZ")==max.getZ();
    }
    /** 在 level 的维度里以 key 保护两个对角方块围成的长方体；已有完全相同的区域时返回 false。 */
    public boolean protect(Level level, String key, BlockPos a, BlockPos b) {
        if (hasRegion(level, key, a, b)) return false;
        var data=data(level.getServer());var list=data.getList("guard_regions",10).copy();
        BlockPos min=min(a,b),max=max(a,b);
        var tag=new CompoundTag();tag.putString("owner",key);tag.putString("dimension",level.dimension().location().toString());
        tag.putInt("minX",min.getX());tag.putInt("minY",min.getY());tag.putInt("minZ",min.getZ());
        tag.putInt("maxX",max.getX());tag.putInt("maxY",max.getY());tag.putInt("maxZ",max.getZ());list.add(tag);
        save(data,list);
        return true;
    }
    /** 撤销 key 在 level 维度里与两个对角方块完全相同的区域。 */
    public boolean unprotect(Level level, String key, BlockPos a, BlockPos b) {
        require(level,key);
        BlockPos min=min(a,b),max=max(a,b);
        return remove(level.getServer(),tag->key.equals(tag.getString("owner"))&&same(tag,level,min,max))>0;
    }
    /** 撤销 key 在所有维度的区域，返回撤销数量。 */
    public int clear(MinecraftServer server, String key) {
        require(key);
        return remove(server,tag->key.equals(tag.getString("owner")));
    }
    public boolean hasRegion(Level level, String key, BlockPos a, BlockPos b) {
        require(level,key);
        BlockPos min=min(a,b),max=max(a,b);
        var list=data(level.getServer()).getList("guard_regions",10);
        for(int i=0;i<list.size();i++) {
            var tag=list.getCompound(i);
            if(key.equals(tag.getString("owner")) && same(tag,level,min,max)) return true;
        }
        return false;
    }
    public List<GuardRegions.Region> regions(MinecraftServer server, String key) {
        require(key);
        var result=new ArrayList<GuardRegions.Region>();
        var list=data(server).getList("guard_regions",10);
        for(int i=0;i<list.size();i++) {
            var tag=list.getCompound(i);
            if(key.equals(tag.getString("owner"))) result.add(GuardRegions.read(tag));
        }
        return result;
    }
    private static int remove(MinecraftServer server, Predicate<CompoundTag> match) {
        var data=data(server);var old=data.getList("guard_regions",10);var kept=new ListTag();
        for(int i=0;i<old.size();i++) if(!match.test(old.getCompound(i))) kept.add(old.get(i));
        int removed=old.size()-kept.size();
        if(removed>0) save(data,kept);
        return removed;
    }
    // 区域缓存按列表对象和版本号失效，每次改动都换新列表。
    private static void save(CompoundTag data, ListTag list) {
        data.put("guard_regions",list);data.putInt("guard_version",data.getInt("guard_version")+1);
    }
    private static void require(String key) {
        if(key==null||key.isBlank()) throw new IllegalArgumentException("拒斥区域需要非空的键");
    }
    private static void require(Level level, String key) {
        require(key);
        if(level.isClientSide) throw new IllegalStateException("拒斥区域只能在服务端读写");
    }
    private static BlockPos min(BlockPos a, BlockPos b) {
        return new BlockPos(Math.min(a.getX(),b.getX()),Math.min(a.getY(),b.getY()),Math.min(a.getZ(),b.getZ()));
    }
    private static BlockPos max(BlockPos a, BlockPos b) {
        return new BlockPos(Math.max(a.getX(),b.getX()),Math.max(a.getY(),b.getY()),Math.max(a.getZ(),b.getZ()));
    }
    public static InteractionResult useItem(ServerPlayer player, Level level, InteractionHand hand, Supplier<InteractionResult> use) {
        long before=state(level).rejections();var inventory=player.getInventory();
        int slot=hand==InteractionHand.MAIN_HAND?inventory.selected:40;
        var result=use.get();
        // 纠正客户端预测，保持服务端当前栈与原交互结果，不执行物品退款。
        if(state(level).rejections()!=before) player.connection.send(new ClientboundContainerSetSlotPacket(-2,0,slot,inventory.getItem(slot)));
        return result;
    }
}
