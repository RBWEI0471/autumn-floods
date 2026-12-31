package com.yhy.autumnfloods.flight;

import com.yhy.autumnfloods.KeyedData;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import net.minecraft.server.level.ServerPlayer;

/**
 * 飞行许可的统一裁决：创造或旁观、脚本按键登记、咒法学飞行记录，任一成立就能飞。
 * 一个来源结束时只有没有别的来源才收回。
 */
public final class FlightService {
    public static final FlightService INSTANCE = new FlightService();
    private static final String GRANTS = "autumnfloods:flight";

    private FlightService() {}

    /** 以 key 登记飞行并立即许可；已登记时返回 false。随玩家保存，死亡后失效。 */
    public boolean grant(ServerPlayer player, String key) {
        require(key);
        boolean added = KeyedData.add(player, GRANTS, key);
        player.getAbilities().mayfly = true;
        player.onUpdateAbilities();
        return added;
    }

    /** 撤销 key 的登记，没有别的来源时收回飞行；未登记时返回 false 且不改动飞行状态。 */
    public boolean revoke(ServerPlayer player, String key) {
        require(key);
        if (!KeyedData.remove(player, GRANTS, key)) return false;
        if (!canFly(player)) {
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
        }
        player.onUpdateAbilities();
        return true;
    }

    public boolean isGranted(ServerPlayer player, String key) {
        require(key);
        return KeyedData.has(player, GRANTS, key);
    }

    /** 当前是否有任一飞行来源。 */
    public boolean canFly(ServerPlayer player) {
        return player.isCreative() || player.isSpectator() || sustained(player);
    }

    /** 让已获许可的玩家进入飞行状态；没有飞行许可时返回 false。 */
    public boolean hover(ServerPlayer player) {
        if (!player.getAbilities().mayfly) return false;
        player.getAbilities().flying = true;
        player.resetFallDistance();
        player.onUpdateAbilities();
        return true;
    }

    /** 与游戏模式无关的来源：脚本登记或咒法学飞行记录。 */
    public static boolean sustained(ServerPlayer player) {
        return hasGrant(player) || IXplatAbstractions.INSTANCE.getFlight(player) != null;
    }

    public static boolean hasGrant(ServerPlayer player) {
        return KeyedData.any(player, GRANTS);
    }

    private static void require(String key) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("飞行需要非空的键");
    }
}
