package com.yhy.autumnfloods.mixin.wisp;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ram.talia.hexal.api.casting.wisp.WispCastingManager;
import ram.talia.hexal.common.entities.TickingWisp;

// 召唤者在别的维度时 Hexal 会取消施法，还回空栈和空渡鸦之思，写回去咒灵就被清空了。取消时留着原来的。
@Mixin(value = TickingWisp.class, remap = false)
abstract class TickingWispCancelMixin {
    private static final String CALLBACK = "castCallback(Lram/talia/hexal/api/casting/wisp/WispCastingManager$WispCastResult;)V";

    @WrapWithCondition(method = CALLBACK, at = @At(value = "INVOKE",
            target = "Lram/talia/hexal/common/entities/TickingWisp;setStack(Ljava/util/List;)V"))
    private boolean autumnfloods$keepStack(TickingWisp wisp, List<?> stack, WispCastingManager.WispCastResult result) {
        return !result.getCancelled();
    }

    @WrapWithCondition(method = CALLBACK, at = @At(value = "INVOKE",
            target = "Lram/talia/hexal/common/entities/TickingWisp;setRavenmind(Lnet/minecraft/nbt/CompoundTag;)V"))
    private boolean autumnfloods$keepRavenmind(TickingWisp wisp, CompoundTag ravenmind, WispCastingManager.WispCastResult result) {
        return !result.getCancelled();
    }
}
