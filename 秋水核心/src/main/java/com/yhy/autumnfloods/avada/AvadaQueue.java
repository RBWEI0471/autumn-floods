package com.yhy.autumnfloods.avada;

import com.mojang.logging.LogUtils;
import com.yhy.autumnfloods.AutumnFloods;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class AvadaQueue {
    private static final Logger LOGGER = LogUtils.getLogger();
    // 原版末影龙用 200 次死亡更新完成龙战，给其它死亡演出留少量余量。
    private static final int DEATH_TICK_LIMIT = 256;
    private final MinecraftServer server;
    private final ArrayDeque<AvadaCast> pending = new ArrayDeque<>();
    private AvadaCast processing;
    private final Map<UUID, AvadaCast> casts = new HashMap<>();

    public AvadaQueue(MinecraftServer server) { this.server = server; }

    public static AvadaQueue of(MinecraftServer server) {
        return ((AvadaAccess.Server) server).autumnfloods$avadaQueue();
    }

    void enqueue(AvadaCast cast) {
        var existing = casts.get(cast.targetId);
        if (existing == null) {
            if (locate(cast) == null) {
                cast.result.complete(0);
                return;
            }
            casts.put(cast.targetId, cast);
            pending.addLast(cast);
        }
        else existing.result.whenComplete((stage, error) -> {
            if (error == null) cast.result.complete(stage);
            else cast.result.completeExceptionally(error);
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onDrops(LivingDropsEvent event) {
        recordDrop(event.getEntity(), true);
    }

    public static void recordDrop(LivingEntity entity, boolean deathEvent) {
        if (entity.level() instanceof ServerLevel level) {
            var queue = of(level.getServer());
            var cast = queue.casts.get(entity.getUUID());
            if (cast != null && cast.target == entity && (deathEvent || queue.processing == cast || cast.awaitingDeath))
                cast.droppedLoot = true;
        }
    }

    public void drain() {
        for (int remaining = pending.size(); remaining > 0; remaining--) {
            var cast = pending.removeFirst();
            processing = cast;
            try {
                if (process(cast)) pending.addLast(cast);
                else {
                    casts.remove(cast.targetId, cast);
                    cast.result.complete(cast.stage);
                }
            } catch (RuntimeException error) {
                casts.remove(cast.targetId, cast);
                LOGGER.warn("Avada failed for {}", cast.targetId, error);
                cast.result.completeExceptionally(error);
            } finally {
                processing = null;
            }
        }
    }

    private boolean process(AvadaCast cast) {
        Entity present = locate(cast);
        if (present == null) {
            if (!cast.awaitingAbsence) {
                cast.awaitingAbsence = true;
                return true;
            }
            if (!cast.droppedLoot && cast.target instanceof LivingEntity living)
                AvadaInternals.finishAttempt(living, () -> AvadaInternals.supplementLoot(living, cast.player));
            return false;
        }
        if (present instanceof Player) return false;
        if (present != cast.target) {
            cast.target = present;
            cast.whitened = false;
            cast.tailAttempted = false;
        }
        if (cast.awaitingDeath || cast.awaitingAbsence) {
            cast.awaitingDeath = false;
            cast.awaitingAbsence = false;
            if (!cast.tailAttempted && present instanceof LivingEntity living && AvadaWhiteboard.dying(cast, living)) {
                cast.tailAttempted = true;
                finishDeath(cast, living);
                var after = locate(cast);
                if (after == null) {
                    cast.awaitingAbsence = true;
                    return true;
                }
                if (after instanceof Player) return false;
                if (after == present && AvadaWhiteboard.dying(cast, living)) return false;
                if (after != present) cast.whitened = false;
                cast.target = after;
            }
            if (!next(cast)) return false;
        }
        do {
            try {
                AvadaService.ordinaryAttempt(cast);
            } catch (RuntimeException error) {
                attemptFailed(cast.target, error);
            }
            present = locate(cast);
            if (present == null) {
                cast.awaitingAbsence = true;
                return true;
            }
            if (present instanceof Player) return false;
            if (present != cast.target) cast.whitened = false;
            cast.target = present;
            if (present instanceof LivingEntity living && AvadaWhiteboard.dying(cast, living)) {
                cast.awaitingDeath = true;
                return true;
            }
        } while (next(cast));
        return false;
    }

    private boolean next(AvadaCast cast) {
        if (!(cast.target instanceof LivingEntity) || cast.stage >= AvadaStage.WHITEBOARD) return false;
        cast.stage++;
        cast.tailAttempted = false;
        return true;
    }

    private Entity locate(AvadaCast cast) {
        Entity current = cast.level.getEntity(cast.targetId);
        if (current != null) return current;
        for (ServerLevel level : server.getAllLevels()) {
            if (level == cast.level) continue;
            current = level.getEntity(cast.targetId);
            if (current != null) {
                cast.level = level;
                return current;
            }
        }
        return null;
    }

    private void finishDeath(AvadaCast cast, LivingEntity living) {
        if (!cast.whitened) {
            try {
                for (int i = 0; i < DEATH_TICK_LIMIT && cast.level.getEntity(cast.targetId) == living; i++)
                    ((AvadaAccess.LivingActions) living).autumnfloods$avadaDeathTick(false);
            } catch (RuntimeException error) {
                attemptFailed(living, error);
            }
        }
        if (cast.level.getEntity(cast.targetId) == living) AvadaWhiteboard.finishDeath(cast, living);
    }

    public static void attemptFailed(Entity target, RuntimeException error) {
        LOGGER.debug("Avada attempt for {} failed", target.getUUID(), error);
    }
}
