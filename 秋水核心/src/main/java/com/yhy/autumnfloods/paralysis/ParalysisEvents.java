package com.yhy.autumnfloods.paralysis;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// 最高优先级，排在脚本与其他模组的交互回调之前。
@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class ParalysisEvents {
    private ParalysisEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useItem(PlayerInteractEvent.RightClickItem event) {
        if (!ParalysisService.paralyzed(event.getEntity())) return;
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!ParalysisService.paralyzed(event.getEntity())) return;
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useEntity(PlayerInteractEvent.EntityInteract event) {
        if (!ParalysisService.paralyzed(event.getEntity())) return;
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useEntityAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!ParalysisService.paralyzed(event.getEntity())) return;
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hitBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (ParalysisService.paralyzed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void dig(PlayerEvent.BreakSpeed event) {
        if (ParalysisService.paralyzed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void swing(AttackEntityEvent event) {
        if (ParalysisService.paralyzed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void pierce(LivingAttackEvent event) {
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide && ParalysisService.paralyzed(entity)
                && ((ParalysisAccess) entity).af$paralysisBreaksInvulnerability()) {
            entity.invulnerableTime = 0;
        }
    }

    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof LivingEntity living
                && ParalysisService.paralyzed(living)) {
            ParalysisNetwork.send(player, living);
        }
    }

    // 近身与接触伤害；已经射出的弹射物不拦。
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void melee(LivingAttackEvent event) {
        if (event.getSource().getDirectEntity() instanceof LivingEntity attacker && ParalysisService.paralyzed(attacker)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void startUsing(LivingEntityUseItemEvent.Start event) {
        if (ParalysisService.paralyzed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.isUsingItem() && ParalysisService.paralyzed(entity)) entity.stopUsingItem();
    }
}
