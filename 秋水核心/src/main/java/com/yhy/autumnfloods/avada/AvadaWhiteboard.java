package com.yhy.autumnfloods.avada;

import java.util.List;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.registries.ForgeRegistries;

public final class AvadaWhiteboard {
    private AvadaWhiteboard() {}

    public static boolean active(Object receiver) {
        return receiver instanceof AvadaAccess.LivingActions living && living.autumnfloods$avadaWhiteboardActive();
    }

    static void attempt(AvadaCast cast) {
        if (!(cast.target instanceof LivingEntity living) || living.isDeadOrDying()) return;
        var actions = (AvadaAccess.LivingActions) living;
        if (!available(living, actions)) return;
        strip(cast, living, actions);
        cast.whitened = true;
        // 剥除后先让目标本身判死，保留它的原有死亡流程及前级已经结算的掉落。
        if (living.isDeadOrDying() || cast.level.getEntity(cast.targetId) != living) return;
        whileWhiteboard(actions, () -> {
            var data = living.getEntityData();
            var health = actions.autumnfloods$avadaVanillaHealth();
            // 前级 die 若被拦截，零血会让原版 hurt 提前返回；尚未真正 die 时才恢复至极小生命。
            if (!actions.autumnfloods$avadaVanillaDead() && data.get(health) == 0F) data.set(health, AvadaHealth.FLOOR);
            AvadaService.gentle(living, cast.player, cast.level, () -> isDyingOutsideWhiteboard(living, actions));
        });
        if (!living.isDeadOrDying() && cast.level.getEntity(cast.targetId) == living)
            whileWhiteboard(actions, () -> actions.autumnfloods$avadaForceDeath(cast.player));
    }

    static boolean dying(AvadaCast cast, LivingEntity living) {
        if (living.isDeadOrDying()) return true;
        if (!cast.whitened) return false;
        var actions = (AvadaAccess.LivingActions) living;
        actions.autumnfloods$avadaWhiteboard(true);
        try {
            return living.isDeadOrDying();
        } finally {
            actions.autumnfloods$avadaWhiteboard(false);
        }
    }

    static void finishDeath(AvadaCast cast, LivingEntity living) {
        var actions = (AvadaAccess.LivingActions) living;
        if (!available(living, actions)) return;
        if (!cast.whitened) strip(cast, living, actions);
        cast.whitened = true;
        whileWhiteboard(actions, () -> {
            // 原版在死亡计时恰好到 20 时移除；自定义死亡演出可能已把计数推进到 20 以后。
            living.deathTime = Math.max(0, Math.min(living.deathTime, 19));
            for (int i = 0; i < 20 && cast.level.getEntity(cast.targetId) == living; i++)
                actions.autumnfloods$avadaDeathTick(true);
        });
    }

    private static boolean available(LivingEntity living, AvadaAccess.LivingActions actions) {
        Class<?> type = living.getClass();
        return actions.autumnfloods$avadaWhiteboardOwner() == type
                || type.getName().startsWith("net.minecraft.") && AvadaLoaderLink.weaver() != null;
    }

    private static void strip(AvadaCast cast, LivingEntity living, AvadaAccess.LivingActions actions) {
        living.invalidateCaps();

        var effects = actions.autumnfloods$avadaEffects();
        if (!effects.isEmpty()) {
            var removed = List.copyOf(effects.keySet());
            effects.clear();
            actions.autumnfloods$avadaEffectsDirty();
            for (var effect : removed) {
                cast.level.getChunkSource().broadcast(living, new ClientboundRemoveMobEffectPacket(living.getId(), effect));
            }
        }

        var attributes = actions.autumnfloods$avadaAttributes();
        for (var attribute : ForgeRegistries.ATTRIBUTES) {
            var instance = attributes.getInstance(attribute);
            if (instance != null) instance.removeModifiers();
        }

        var entity = (AvadaAccess.EntityActions) living;
        entity.autumnfloods$avadaClearInvulnerability();
        var persistent = entity.autumnfloods$avadaPersistentData();
        if (persistent != null) persistent.getAllKeys().clear();
    }

    private static void whileWhiteboard(AvadaAccess.LivingActions actions, Runnable attempt) {
        actions.autumnfloods$avadaWhiteboard(true);
        try {
            attempt.run();
        } finally {
            actions.autumnfloods$avadaWhiteboard(false);
        }
    }

    private static boolean isDyingOutsideWhiteboard(LivingEntity living, AvadaAccess.LivingActions actions) {
        actions.autumnfloods$avadaWhiteboard(false);
        try {
            return living.isDeadOrDying();
        } finally {
            actions.autumnfloods$avadaWhiteboard(true);
        }
    }
}
