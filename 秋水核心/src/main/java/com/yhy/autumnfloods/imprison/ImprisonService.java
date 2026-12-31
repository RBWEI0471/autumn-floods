package com.yhy.autumnfloods.imprison;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class ImprisonService {
    public static final ImprisonService INSTANCE = new ImprisonService();
    private ImprisonService() {}

    public boolean isImprisoned(Entity entity) { return locked(entity); }

    public static boolean locked(Entity entity) {
        return ((ImprisonAccess) entity).af$isImprisoned();
    }

    public void begin(Entity entity, int ticks) {
        if (ticks <= 0) throw new IllegalArgumentException("囚禁刻数须大于 0：" + ticks);
        if (entity.level().isClientSide) return;
        boolean connected = entity instanceof ServerPlayer player && player.connection != null;
        if (connected && !locked(entity)) entity.teleportTo(entity.getX(), entity.getY(), entity.getZ());
        ((ImprisonAccess) entity).af$beginImprison(ticks);
        if (connected) ImprisonNetwork.send((ServerPlayer) entity, ticks);
    }

    /** 提前解除囚禁；原本未囚禁时返回 false。 */
    public boolean release(Entity entity) {
        if (entity.level().isClientSide || !locked(entity)) return false;
        ((ImprisonAccess) entity).af$beginImprison(0);
        if (entity instanceof ServerPlayer player && player.connection != null) ImprisonNetwork.send(player, 0);
        return true;
    }
}
