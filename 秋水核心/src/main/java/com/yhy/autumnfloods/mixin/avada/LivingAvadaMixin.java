package com.yhy.autumnfloods.mixin.avada;

import com.yhy.autumnfloods.avada.AvadaAccess;
import com.yhy.autumnfloods.avada.AvadaQueue;
import java.util.Map;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntity.class)
abstract class LivingAvadaMixin implements AvadaAccess.LivingActions {
    @Shadow @Final private static EntityDataAccessor<Float> DATA_HEALTH_ID;
    @Shadow protected Player lastHurtByPlayer;
    @Shadow protected int lastHurtByPlayerTime;
    @Shadow protected boolean dead;
    @Shadow @Final private Map<MobEffect, MobEffectInstance> activeEffects;
    @Shadow private boolean effectsDirty;
    @Shadow @Final private AttributeMap attributes;
    @Unique protected boolean autumnfloods$avadaWhiteboardActive;

    @Override
    public boolean autumnfloods$avadaWhiteboardActive() { return autumnfloods$avadaWhiteboardActive; }

    @Shadow protected abstract void tickDeath();

    @Override
    public void autumnfloods$avadaDeathTick(boolean vanilla) {
        if (vanilla) autumnfloods$avadaBaseDeathTick();
        else tickDeath();
    }

    @Unique
    private void autumnfloods$avadaBaseDeathTick() {
        tickDeath();
    }

    @Override
    public EntityDataAccessor<Float> autumnfloods$avadaVanillaHealth() {
        return DATA_HEALTH_ID;
    }

    @Override
    public boolean autumnfloods$avadaVanillaDead() {
        return dead;
    }

    @Override
    public Class<?> autumnfloods$avadaWhiteboardOwner() {
        return null;
    }

    @Override
    public void autumnfloods$avadaWhiteboard(boolean active) {
        autumnfloods$avadaWhiteboardActive = active;
    }

    @Override
    public Map<MobEffect, MobEffectInstance> autumnfloods$avadaEffects() {
        return activeEffects;
    }

    @Override
    public void autumnfloods$avadaEffectsDirty() {
        effectsDirty = true;
    }

    @Override
    public AttributeMap autumnfloods$avadaAttributes() {
        return attributes;
    }

    @Override
    public void autumnfloods$avadaCredit(Player player) {
        ((LivingEntity) (Object) this).setLastHurtByMob(player);
        lastHurtByPlayer = player;
        lastHurtByPlayerTime = 100;
    }

    @Override
    public void autumnfloods$avadaForceDeath(Player player) {
        LivingEntity target = (LivingEntity) (Object) this;
        // 走到这里血量可能已经是 0，白板状态下要看 dead 才知道有没有真的死过。
        if (autumnfloods$avadaWhiteboardActive ? dead : target.isDeadOrDying()) return;
        var source = target.damageSources().playerAttack(player);
        autumnfloods$avadaCredit(player);
        try {
            target.getEntityData().set(DATA_HEALTH_ID, 0F);
            target.die(source);
        } catch (RuntimeException error) {
            AvadaQueue.attemptFailed(target, error);
        }
        if (target.level() instanceof net.minecraft.server.level.ServerLevel level
                && level.getEntity(target.getUUID()) == target
                && !(autumnfloods$avadaWhiteboardActive ? dead : target.isDeadOrDying()))
            autumnfloods$avadaBaseDie(source);
    }

    @Unique
    private void autumnfloods$avadaBaseDie(DamageSource source) {
        // 插件会把这里改成 INVOKESPECIAL，直接调 LivingEntity.die，跳过子类的覆写。
        ((LivingEntity) (Object) this).die(source);
    }
}
