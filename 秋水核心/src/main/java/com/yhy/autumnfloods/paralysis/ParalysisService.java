package com.yhy.autumnfloods.paralysis;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;

// 麻痹记在实体上，不是状态效果，免疫状态效果的生物同样生效。只在内存中，不随存档保存。
// 非玩家生物不运行自身 tick，只结算身体状态；玩家只禁止移动与操作。客户端只存开关，由服务端发包。
public final class ParalysisService {
    public static final ParalysisService INSTANCE = new ParalysisService();
    private final Set<LivingEntity> active = Collections.newSetFromMap(new IdentityHashMap<>());

    private ParalysisService() {}

    public static boolean paralyzed(Entity entity) {
        return entity instanceof LivingEntity living && !living.isDeadOrDying()
                && ((ParalysisAccess) living).af$paralysisTicks() > 0;
    }

    public boolean isParalyzed(Entity entity) { return paralyzed(entity); }

    public int remaining(Entity entity) {
        return paralyzed(entity) ? ((ParalysisAccess) entity).af$paralysisTicks() : 0;
    }

    /** 在剩余时间上累加；breaksInvulnerability 为真时到麻痹结束前受伤不受无敌帧限制。 */
    public void add(Entity entity, int ticks, boolean breaksInvulnerability) {
        if (entity.level().isClientSide || ticks <= 0 || !(entity instanceof LivingEntity living)
                || living.isDeadOrDying()) return;
        ParalysisAccess access = (ParalysisAccess) living;
        int before = access.af$paralysisTicks();
        access.af$setParalysis(before + ticks, breaksInvulnerability || access.af$paralysisBreaksInvulnerability());
        active.add(living);
        if (before == 0) ParalysisNetwork.broadcast(living, true);
    }

    public boolean release(Entity entity) {
        if (entity.level().isClientSide || !(entity instanceof LivingEntity living)
                || ((ParalysisAccess) living).af$paralysisTicks() == 0) return false;
        ((ParalysisAccess) living).af$setParalysis(0, false);
        active.remove(living);
        ParalysisNetwork.broadcast(living, false);
        return true;
    }

    /** 本服务器中正在麻痹的生物。 */
    public List<LivingEntity> list(MinecraftServer server) {
        active.removeIf(living -> living.isRemoved() || !paralyzed(living));
        List<LivingEntity> result = new ArrayList<>();
        for (LivingEntity living : active) if (living.getServer() == server) result.add(living);
        return result;
    }

    // 世界更新实体的调用点：返回 true 时照常执行原来的 tick。计时在这里走，不依赖实体自己的 tick。
    public static boolean tick(Entity entity) {
        if (!(entity instanceof LivingEntity living)) return true;
        ParalysisAccess access = (ParalysisAccess) living;
        int ticks = access.af$paralysisTicks();
        if (ticks == 0) return true;
        boolean client = living.level().isClientSide;
        if (living.isDeadOrDying()) {
            if (!client) INSTANCE.release(living);
            return true;
        }
        if (!client) {
            if (ticks == 1) INSTANCE.release(living);
            else access.af$setParalysis(ticks - 1, access.af$paralysisBreaksInvulnerability());
        }
        return living instanceof Player;
    }

    // 代替生物自己的 tick：燃烧、窒息、溺水、状态效果和计时照算，AI 和动作都停。
    public static void body(LivingEntity living) {
        living.baseTick();
        if (living.level().isClientSide) ((ParalysisAccess) living).af$followServer();
    }

    // 原版在 travel 里结算的受力：只保留惯性、重力、阻力和相关效果，没有自主移动。乘客随载具，不走这里。
    public static void fall(LivingEntity living) {
        if (living.level().isClientSide || living.isDeadOrDying()) return;
        living.move(MoverType.SELF, living.getDeltaMovement());
        Vec3 velocity = living.getDeltaMovement();
        double gravity = living.isNoGravity() ? 0 : living.getAttributeValue(ForgeMod.ENTITY_GRAVITY.get());
        if (velocity.y <= 0 && living.hasEffect(MobEffects.SLOW_FALLING)) {
            gravity = Math.min(gravity, 0.01);
            living.resetFallDistance();
        }
        if (living.isInWater()) {
            velocity = velocity.scale(0.8).add(0, -gravity / 16, 0);
        } else if (living.isInLava()) {
            velocity = velocity.scale(0.5).add(0, -gravity / 4, 0);
        } else {
            double friction = living.onGround()
                    ? living.level().getBlockState(living.getOnPos()).getFriction(living.level(), living.getOnPos(), living) * 0.91
                    : 0.91;
            MobEffectInstance levitation = living.getEffect(MobEffects.LEVITATION);
            double vertical = levitation == null ? velocity.y - gravity
                    : velocity.y + (0.05 * (levitation.getAmplifier() + 1) - velocity.y) * 0.2;
            if (levitation != null) living.resetFallDistance();
            velocity = new Vec3(velocity.x * friction, vertical * 0.98, velocity.z * friction);
        }
        living.setDeltaMovement(velocity);
    }
    /** 两端世界的注入共用：只换掉实体自身的 tick。 */
    public static void runTick(Entity entity, Operation<Void> original) {
        if (tick(entity)) {
            original.call(entity);
        } else {
            body((LivingEntity) entity);
            fall((LivingEntity) entity);
        }
    }

    public static void runRideTick(Entity entity, Operation<Void> original) {
        if (tick(entity)) {
            original.call(entity);
        } else {
            entity.setDeltaMovement(Vec3.ZERO);
            body((LivingEntity) entity);
            if (entity.isPassenger()) entity.getVehicle().positionRider(entity);
        }
    }
}
