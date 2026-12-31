package com.yhy.autumnfloods.avada;

import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.player.Player;

public final class AvadaAccess {
    private AvadaAccess() {}

    public interface Server {
        AvadaQueue autumnfloods$avadaQueue();
    }

    public interface EntityActions {
        void autumnfloods$avadaClearInvulnerability();
        CompoundTag autumnfloods$avadaPersistentData();
    }

    public interface LivingActions {
        void autumnfloods$avadaForceDeath(Player player);
        void autumnfloods$avadaDeathTick(boolean vanilla);
        void autumnfloods$avadaCredit(Player player);
        EntityDataAccessor<Float> autumnfloods$avadaVanillaHealth();
        boolean autumnfloods$avadaVanillaDead();
        Class<?> autumnfloods$avadaWhiteboardOwner();
        void autumnfloods$avadaWhiteboard(boolean active);
        boolean autumnfloods$avadaWhiteboardActive();
        Map<MobEffect, MobEffectInstance> autumnfloods$avadaEffects();
        void autumnfloods$avadaEffectsDirty();
        AttributeMap autumnfloods$avadaAttributes();
    }

    public interface Data {
        List<EntityDataAccessor<Float>> autumnfloods$avadaFloatSlots();
    }

}
