package com.yhy.autumnfloods.time;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import dev.latvian.mods.kubejs.core.WithPersistentData;

public final class ActorState {
    private final LivingEntity actor;
    public ActorState(LivingEntity actor) { this.actor = actor; }
    public double swingProgress;
    public double useCarry;
    private double travelRate;
    private Vec3 travelVelocity;
    private double rateBase;
    private long rateNanos;
    private boolean rateFalling;
    public double actionCarry;
    public boolean actionFrame;

    public double reserveAt(long now) {
        if (rateNanos == 0L) return 1.0;
        double elapsed = (now - rateNanos) / 20_000_000_000.0;
        return Math.max(0.0, Math.min(1.0, rateBase + (rateFalling ? -elapsed : elapsed)));
    }

    public double reserve() { return reserveAt(System.nanoTime()); }

    public void setReserve(double rate, boolean falling, long now) {
        rateBase = Math.max(0.0, Math.min(1.0, rate));
        rateNanos = now;
        rateFalling = falling;
    }

    public void advanceActions(double rate) {
        if (rate >= 1.0) {
            actionCarry = 0.0;
            actionFrame = true;
        } else {
            actionCarry += rate;
            actionFrame = actionCarry >= 1.0;
            if (actionFrame) actionCarry -= 1.0;
        }
    }

    public void saveReserve() {
        LivingEntity actor = this.actor;
        if (actor.level().isClientSide) return;
        CompoundTag data = ((WithPersistentData)actor).kjs$getPersistentData();
        data.putDouble("af_timestop_rate", reserve());
    }

    public void loadReserve() {
        CompoundTag data = ((WithPersistentData)this.actor).kjs$getPersistentData();
        if (!data.contains("af_timestop_rate")) return;
        setReserve(data.getDouble("af_timestop_rate"), false, System.nanoTime());
    }

    public void inheritReserve(LivingEntity original) {
        ActorState source = TimeHooks.actor(original);
        // 时停中换实体（末地返回）时施法者的下降状态随之继承。
        setReserve(source.reserve(), source.rateFalling, System.nanoTime());
        saveReserve();
    }

    private double actorSpeed() {
        LivingEntity actor = this.actor;
        return (TimeHooks.state(actor.level())).actionSpeed(actor);
    }

    public void beforeTravel() {
        travelRate = actorSpeed();
        if (travelRate > 0.0 && travelRate < 1.0)
            travelVelocity = (this.actor).getDeltaMovement();
    }

    public void afterTravel() {
        if (travelRate <= 0.0 || travelRate >= 1.0) return;
        LivingEntity actor = this.actor;
        Vec3 after = actor.getDeltaMovement(), before = travelVelocity;
        actor.setDeltaMovement(new Vec3(
            after.x == 0.0 ? 0.0 : before.x + (after.x - before.x) * travelRate,
            after.y == 0.0 ? 0.0 : before.y + (after.y - before.y) * travelRate,
            after.z == 0.0 ? 0.0 : before.z + (after.z - before.z) * travelRate));
    }

    public boolean slowSwing(int duration) {
        double rate = actorSpeed();
        LivingEntity actor = this.actor;
        if (rate >= 1.0) {
            swingProgress = actor.swinging ? actor.swingTime + 1 : 0;
            if (swingProgress >= duration) swingProgress = 0.0;
            return false;
        }
        if (actor.swinging) {
            swingProgress += rate;
            if (swingProgress >= duration) {
                swingProgress = 0.0;
                actor.swinging = false;
            }
        } else swingProgress = 0.0;
        actor.swingTime = (int)swingProgress;
        actor.attackAnim = (float)(swingProgress / duration);
        return true;
    }

    public boolean skipUseTick() {
        LivingEntity actor = this.actor;
        double rate = actorSpeed();
        if (!actor.isUsingItem() || rate >= 1.0) {
            useCarry = 0.0;
            return false;
        }
        useCarry += rate;
        if (useCarry < 1.0) return true;
        useCarry -= 1.0;
        return false;
    }
}
