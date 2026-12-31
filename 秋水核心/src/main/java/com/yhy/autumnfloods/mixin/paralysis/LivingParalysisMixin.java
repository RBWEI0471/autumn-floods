package com.yhy.autumnfloods.mixin.paralysis;

import com.yhy.autumnfloods.paralysis.ParalysisAccess;
import com.yhy.autumnfloods.paralysis.ParalysisService;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingParalysisMixin implements ParalysisAccess {
    @Unique private int autumnfloods$paralysisTicks;
    @Unique private boolean autumnfloods$breaksInvulnerability;

    public int af$paralysisTicks() { return autumnfloods$paralysisTicks; }
    public boolean af$paralysisBreaksInvulnerability() { return autumnfloods$breaksInvulnerability; }
    public void af$setParalysis(int ticks, boolean breaksInvulnerability) {
        autumnfloods$paralysisTicks = ticks;
        autumnfloods$breaksInvulnerability = breaksInvulnerability;
    }

    @Shadow protected int lerpSteps;
    @Shadow protected double lerpX;
    @Shadow protected double lerpY;
    @Shadow protected double lerpZ;
    @Shadow protected double lerpYRot;
    @Shadow protected double lerpXRot;
    @Shadow protected double lyHeadRot;
    @Shadow protected int lerpHeadSteps;

    public void af$followServer() {
        LivingEntity self = (LivingEntity) (Object) this;
        if (lerpSteps > 0) {
            self.setPos(self.getX() + (lerpX - self.getX()) / lerpSteps, self.getY() + (lerpY - self.getY()) / lerpSteps,
                    self.getZ() + (lerpZ - self.getZ()) / lerpSteps);
            self.setYRot(self.getYRot() + (float) Mth.wrapDegrees(lerpYRot - self.getYRot()) / lerpSteps);
            self.setXRot(self.getXRot() + (float) (lerpXRot - self.getXRot()) / lerpSteps);
            lerpSteps--;
        }
        if (lerpHeadSteps > 0) {
            self.yHeadRot += (float) Mth.wrapDegrees(lyHeadRot - self.yHeadRot) / lerpHeadSteps;
            lerpHeadSteps--;
        }
        // 更新两次，上一刻与当前的幅度都归零。
        self.walkAnimation.update(0, 1);
        self.walkAnimation.update(0, 1);
    }

    // 受击会让肢体猛甩一下，麻痹中的生物不甩。
    @Inject(method = "handleDamageEvent", at = @At("RETURN"))
    private void autumnfloods$noFlail(DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (ParalysisService.paralyzed(self)) self.walkAnimation.setSpeed(0);
    }

    // 玩家不停实体更新，靠这里让两端都不接受移动与跳跃输入。
    @Inject(method = "isImmobile", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$paralyzed(CallbackInfoReturnable<Boolean> cir) {
        if (ParalysisService.paralyzed((LivingEntity) (Object) this)) cir.setReturnValue(true);
    }
}
