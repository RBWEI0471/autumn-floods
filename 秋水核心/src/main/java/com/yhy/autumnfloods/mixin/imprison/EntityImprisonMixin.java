package com.yhy.autumnfloods.mixin.imprison;

import com.yhy.autumnfloods.imprison.ImprisonAccess;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 优先级比时停低，织入得晚，插在方法最前面，所以先判囚禁再判时停。
@Mixin(value = Entity.class, priority = 1100)
public abstract class EntityImprisonMixin implements ImprisonAccess {
    @Shadow private Vec3 deltaMovement;
    @Shadow public int tickCount;
    @Shadow public abstract MinecraftServer getServer();
    @Unique private int af$imprisonStart;
    @Unique private int af$imprisonTicks;
    @Unique private int af$imprisonClock() {
        var server = getServer();
        return server == null ? tickCount : server.getTickCount();
    }
    @Override public boolean af$isImprisoned() {
        if (af$imprisonTicks == 0) return false;
        if (Integer.compareUnsigned(af$imprisonClock() - af$imprisonStart, af$imprisonTicks) < 0) return true;
        af$imprisonTicks = 0;
        return false;
    }
    @Override public void af$beginImprison(int ticks) {
        // 直接清字段。setDeltaMovement 在囚禁时会被拦下。
        if (ticks > 0) deltaMovement = Vec3.ZERO;
        af$imprisonStart = af$imprisonClock();
        af$imprisonTicks = ticks;
    }
    @Inject(method = {"move", "setPosRaw", "absMoveTo(DDD)V", "moveTo(DDDFF)V",
            "setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V", "teleportTo(DDD)V", "teleportToWithTicket"},
            at = @At("HEAD"), cancellable = true, require = 7)
    private void af$holdPosition(CallbackInfo ci) { if (af$isImprisoned()) ci.cancel(); }
    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z",
            at = @At("HEAD"), cancellable = true)
    private void af$holdTeleport(CallbackInfoReturnable<Boolean> cir) {
        if (af$isImprisoned()) cir.setReturnValue(false);
    }
}
