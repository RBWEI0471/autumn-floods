package com.yhy.autumnfloods.avada;

import cpw.mods.modlauncher.api.INameMappingService;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

final class AvadaInternals {
    private static final MethodHandle BASE_DEATH_LOOT = baseDeathLoot();

    private AvadaInternals() {}

    private static MethodHandle baseDeathLoot() {
        try {
            var living = MethodHandles.privateLookupIn(LivingEntity.class, MethodHandles.lookup());
            String name = ObfuscationReflectionHelper.remapName(INameMappingService.Domain.METHOD, "m_6668_");
            return living.findSpecial(LivingEntity.class, name, MethodType.methodType(void.class, DamageSource.class),
                    LivingEntity.class);
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    @FunctionalInterface
    interface Attempt { void run() throws Throwable; }

    static void finishAttempt(Entity target, Attempt attempt) {
        try {
            attempt.run();
        } catch (LinkageError | ThreadDeath | VirtualMachineError error) {
            throw error;
        } catch (Throwable error) {
            AvadaQueue.attemptFailed(target, new IllegalStateException("Avada completion failed", error));
        }
    }

    static void supplementLoot(LivingEntity entity, Player player) throws Throwable {
        ((AvadaAccess.LivingActions) entity).autumnfloods$avadaCredit(player);
        BASE_DEATH_LOOT.invokeExact(entity, entity.damageSources().playerAttack(player));
    }
}
