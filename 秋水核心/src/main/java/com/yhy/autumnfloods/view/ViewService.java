package com.yhy.autumnfloods.view;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import com.yhy.autumnfloods.mixin.view.ChunkMapViewAccess;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * 让玩家从另一个实体的位置观看：身体不动，只换客户端的镜头。目标须在身体视距以内、客户端拿得到它。
 * 潜行、受伤、死亡、目标消失或超出视距、换维度和掉线时结束。
 */
public final class ViewService {
    public static final ViewService INSTANCE = new ViewService();
    private static final Map<UUID, Entity> VIEWS = new HashMap<>();

    private ViewService() {}

    /** 目标须是身体视距以内另一个存在的实体；已在观看时改看新目标。 */
    public boolean start(ServerPlayer player, Entity target) {
        if (target == player || target.isRemoved() || !canSee(player, target)) return false;
        VIEWS.put(player.getUUID(), target);
        ViewNetwork.start(player, target.getId());
        return true;
    }

    public boolean stop(ServerPlayer player) {
        if (VIEWS.remove(player.getUUID()) == null) return false;
        ViewNetwork.stop(player);
        return true;
    }

    public boolean isViewing(ServerPlayer player) {
        return VIEWS.containsKey(player.getUUID());
    }

    @Nullable
    public Entity target(ServerPlayer player) {
        return VIEWS.get(player.getUUID());
    }

    /** 同一维度、但在身体视距以外（客户端拿不到它）。 */
    public boolean tooFar(ServerPlayer player, Entity target) {
        return target.level() == player.level() && !canSee(player, target);
    }

    private static boolean canSee(ServerPlayer player, Entity target) {
        if (target.level() != player.level()) return false;
        var chunkMap = (ChunkMapViewAccess) player.serverLevel().getChunkSource().chunkMap;
        var tracked = chunkMap.autumnfloods$entities().get(target.getId());
        return tracked != null && ((ViewTracked) tracked).autumnfloods$seenBy(player);
    }

    static void tick(MinecraftServer server) {
        if (VIEWS.isEmpty()) return;
        for (UUID id : new ArrayList<>(VIEWS.keySet())) {
            Entity target = VIEWS.get(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                VIEWS.remove(id);
            } else if (player.isShiftKeyDown() || !player.isAlive() || target.isRemoved() || !canSee(player, target)) {
                INSTANCE.stop(player);
            }
        }
    }

    static void clear() {
        VIEWS.clear();
    }
}
