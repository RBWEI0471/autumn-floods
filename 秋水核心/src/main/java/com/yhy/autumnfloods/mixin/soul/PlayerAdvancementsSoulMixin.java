package com.yhy.autumnfloods.mixin.soul;

import com.yhy.autumnfloods.soul.SoulPlayer;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 分身的成就读本体的，且不授予、不撤销。 */
@Mixin(PlayerAdvancements.class)
abstract class PlayerAdvancementsSoulMixin {
    @Shadow private ServerPlayer player;

    @Inject(method = "getOrStartProgress", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$ownerProgress(Advancement advancement, CallbackInfoReturnable<AdvancementProgress> cir) {
        if (player instanceof SoulPlayer soul && soul.owner() != null) {
            cir.setReturnValue(soul.owner().getAdvancements().getOrStartProgress(advancement));
        }
    }

    @Inject(method = {"award", "revoke"}, at = @At("HEAD"), cancellable = true)
    private void autumnfloods$keepOwner(Advancement advancement, String criterion, CallbackInfoReturnable<Boolean> cir) {
        if (player instanceof SoulPlayer) cir.setReturnValue(false);
    }
}
