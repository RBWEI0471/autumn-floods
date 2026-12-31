package com.yhy.autumnfloods.stealth;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class StealthEvents {
    private static final StealthService STEALTH = StealthService.INSTANCE;

    private StealthEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hurt(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker != event.getEntity()
                && !attacker.level().isClientSide && (attacker instanceof ServerPlayer || STEALTH.granted(attacker)))
            STEALTH.revealByDamage(attacker);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void changeTarget(LivingChangeTargetEvent event) {
        if (event.getNewTarget() != null && STEALTH.hiddenFromMobs(event.getNewTarget())) event.setCanceled(true);
    }

    // 对生物隐藏时自身引起的振动不发出（幽匿感测体和监守者经此感知）。
    @SubscribeEvent
    public static void vibration(VanillaGameEvent event) {
        if (STEALTH.hiddenFromMobs(event.getCause())) event.setCanceled(true);
    }

    // 进入隐藏时已有的目标，以及绕过索敌入口直接写下的目标，逐刻清掉。只处理 Mob 目标和脑记忆这两个通用接口。
    @SubscribeEvent
    public static void tick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide) return;
        LivingEntity target = mob.getTarget();
        if (target != null && STEALTH.hiddenFromMobs(target)) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
        var brain = mob.getBrain();
        if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT)
                && STEALTH.hiddenFromMobs(brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null)))
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
    }

    // 对生物的左右键无效。取最高优先级，排在脚本和 KubeJS 的交互回调之前。

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void rightEntity(PlayerInteractEvent.EntityInteract event) {
        if (STEALTH.deep(event.getEntity()) && event.getTarget() instanceof LivingEntity) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void rightEntityAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (STEALTH.deep(event.getEntity()) && event.getTarget() instanceof LivingEntity) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(AttackEntityEvent event) {
        if (STEALTH.deep(event.getEntity()) && event.getTarget() instanceof LivingEntity) event.setCanceled(true);
    }

    // 死亡即解除；被取消的死亡不算。
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) STEALTH.leave(player);
        else STEALTH.forgetReveal(event.getEntity().getUUID());
    }

    // 末地返回等非死亡的换实体保留脚本施加的隐藏。
    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        var grants = event.getOriginal().getPersistentData().get(StealthService.GRANTS);
        if (!event.isWasDeath() && grants != null) event.getEntity().getPersistentData().put(StealthService.GRANTS, grants.copy());
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        STEALTH.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        STEALTH.clear();
        StealthShell.clear();
    }
}
