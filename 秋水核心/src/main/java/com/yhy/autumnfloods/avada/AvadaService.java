package com.yhy.autumnfloods.avada;

import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.entity.PartEntity;

/** 索命与万物之终结共用的击杀入口。 */
public final class AvadaService {
    public static final AvadaService INSTANCE = new AvadaService();
    private static final GameProfile FAKE = new GameProfile(
            UUID.nameUUIDFromBytes("autumnfloods:avada".getBytes(StandardCharsets.UTF_8)), "[AutumnFloods]");
    private AvadaService() {}

    /** player 为 null 时由服务端假玩家承担击杀归属。不杀玩家。 */
    public CompletableFuture<Integer> kill(Player player, Entity target, ServerLevel level) {
        while (target instanceof PartEntity<?> part) target = part.getParent();
        if (target == null || target instanceof Player) return CompletableFuture.completedFuture(0);

        var server = level.getServer();
        if (server.isSameThread()) return enqueue(player, target, level);
        var victim = target;
        return server.submit(() -> enqueue(player, victim, level)).thenCompose(result -> result);
    }

    private static CompletableFuture<Integer> enqueue(Player player, Entity target, ServerLevel level) {
        Player killer = player;
        if (killer == null) {
            killer = FakePlayerFactory.get(level, FAKE);
            killer.setPos(target.getX(), target.getY(), target.getZ());
        }
        var cast = new AvadaCast(killer, target, level, AvadaStage.GENTLE);
        AvadaQueue.of(level.getServer()).enqueue(cast);
        return cast.result;
    }

    static void ordinaryAttempt(AvadaCast cast) {
        switch (cast.stage) {
            case AvadaStage.GENTLE -> gentle(cast.target, cast.player, cast.level, () -> false);
            case AvadaStage.FORCE_DEATH -> {
                if (cast.target instanceof LivingEntity living)
                    ((AvadaAccess.LivingActions) living).autumnfloods$avadaForceDeath(cast.player);
            }
            case AvadaStage.WHITEBOARD -> AvadaWhiteboard.attempt(cast);
            default -> throw new IllegalStateException("Invalid ordinary Avada stage " + cast.stage);
        }
    }

    static void gentle(Entity target, Player player, ServerLevel level, BooleanSupplier ownDeath) {
        if (!(target instanceof LivingEntity living)) {
            if (target instanceof Boat || target instanceof AbstractMinecart) breakVehicle(target, player, level);
            else target.remove(Entity.RemovalReason.KILLED);
            return;
        }
        if (living.isDeadOrDying()) return;
        AvadaHealth.lower(living);
        if (ownDeath.getAsBoolean()) return;

        var damage = level.damageSources();
        var sources = List.<Supplier<DamageSource>>of(
                () -> damage.indirectMagic(player, player),
                () -> damage.playerAttack(player),
                () -> damage.arrow(projectile(level, player, EntityType.ARROW), player),
                () -> damage.fireball(projectile(level, player, EntityType.FIREBALL), player),
                () -> damage.explosion(player, player),
                () -> damage.thorns(player));
        for (int i = 0; i < sources.size(); i++) {
            try {
                living.setAbsorptionAmount(0);
                living.invulnerableTime = 0;
                living.hurt(sources.get(i).get(), i == 0 ? 6 : 1);
                if (living instanceof EnderDragon dragon
                        && dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.DYING) {
                    // 飞行中的龙受致命一击会回到 1 点血，再以零血进入原版死亡动画。
                    dragon.setHealth(0);
                }
            } catch (RuntimeException error) {
                AvadaQueue.attemptFailed(living, error);
            }
            if (living.isDeadOrDying() || level.getEntity(living.getUUID()) == null || ownDeath.getAsBoolean()) return;
        }
    }

    private static <T extends Projectile> T projectile(ServerLevel level, Player player, EntityType<T> type) {
        T projectile = type.create(level);
        projectile.setPos(player.getX(), player.getEyeY(), player.getZ());
        projectile.setOwner(player);
        return projectile;
    }

    private static void breakVehicle(Entity target, Player player, ServerLevel level) {
        float damage;
        if (target instanceof Boat boat) damage = boat.getDamage();
        else if (target instanceof AbstractMinecart minecart) damage = minecart.getDamage();
        else return;
        var key = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation("hexcasting", "overcast"));
        var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key);
        // 载具受击值乘 10，累积伤害严格超过 40 才进入原版破坏流程。
        target.hurt(new DamageSource(type, player, player), (40 - damage) / 10 + 0.1f);
    }
}
