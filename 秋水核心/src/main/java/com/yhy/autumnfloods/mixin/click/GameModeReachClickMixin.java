package com.yhy.autumnfloods.mixin.click;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.click.ClickService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 法术左键点方块不受触及距离限制；canReach、canReachRaw 是 Forge 方法，不参与重映射。
@Mixin(ServerPlayerGameMode.class)
public abstract class GameModeReachClickMixin {
    @WrapOperation(method = "handleBlockBreakAction", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;canReach(Lnet/minecraft/core/BlockPos;D)Z", remap = false))
    private boolean af$clickReach(ServerPlayer player, BlockPos pos, double padding, Operation<Boolean> original) {
        return ClickService.INSTANCE.clicking(player) || original.call(player, pos, padding);
    }

    @WrapOperation(method = "handleBlockBreakAction", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;canReachRaw(Lnet/minecraft/core/BlockPos;D)Z", remap = false))
    private boolean af$clickReachRaw(ServerPlayer player, BlockPos pos, double padding, Operation<Boolean> original) {
        return ClickService.INSTANCE.clicking(player) || original.call(player, pos, padding);
    }
}
