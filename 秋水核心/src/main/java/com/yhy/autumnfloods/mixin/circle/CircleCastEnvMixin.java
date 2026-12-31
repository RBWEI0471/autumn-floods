package com.yhy.autumnfloods.mixin.circle;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import com.yhy.autumnfloods.circle.CircleService;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CircleCastEnv.class, remap = false)
public abstract class CircleCastEnvMixin extends CastingEnvironment {
    protected CircleCastEnvMixin(ServerLevel world) { super(world); }

    @Inject(method = "getPrimaryStacks", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$primary(CallbackInfoReturnable<List<HeldItemInfo>> cir) {
        if (CircleService.INSTANCE.hasJar(this)) cir.setReturnValue(CircleService.INSTANCE.primaryStacks((CircleCastEnv) (Object) this));
    }

    @Inject(method = "getUsableStacks", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$usable(StackDiscoveryMode mode, CallbackInfoReturnable<List<ItemStack>> cir) {
        if (CircleService.INSTANCE.hasJar(this)) cir.setReturnValue(CircleService.INSTANCE.usableStacks((CircleCastEnv) (Object) this));
    }

    @Inject(method = "replaceItem", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$replace(Predicate<ItemStack> predicate, ItemStack replacement, InteractionHand hand, CallbackInfoReturnable<Boolean> cir) {
        if (CircleService.INSTANCE.hasJar(this)) cir.setReturnValue(CircleService.INSTANCE.replaceItem((CircleCastEnv) (Object) this, predicate, replacement, hand));
    }

    // Hex 的 CircleCastEnv 继承此方法；沿用父类扣除，再保存被原地修改的罐库存。
    @Override public boolean withdrawItem(Predicate<ItemStack> predicate, int count, boolean actuallyWithdraw) {
        boolean result = super.withdrawItem(predicate, count, actuallyWithdraw);
        if (result && actuallyWithdraw) CircleService.INSTANCE.markChanged((CircleCastEnv) (Object) this);
        return result;
    }
}
