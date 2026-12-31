package com.yhy.autumnfloods.mixin.chaos;

import at.petrak.hexcasting.api.casting.iota.IotaType;
import com.yhy.autumnfloods.chaos.StackSync;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = IotaType.class, remap = false)
abstract class IotaTypeChaosMixin {
    @Shadow
    private static boolean isTooLargeToSerialize(Iterable<?> examinee, int startingCount) {
        throw new AssertionError();
    }

    @Redirect(method = "serialize", at = @At(value = "INVOKE", target =
            "Lat/petrak/hexcasting/api/casting/iota/IotaType;isTooLargeToSerialize(Ljava/lang/Iterable;I)Z"))
    private static boolean autumnfloods$allowInsideWholeStack(Iterable<?> examinee, int startingCount) {
        return !StackSync.inWholeStack() && isTooLargeToSerialize(examinee, startingCount);
    }
}
