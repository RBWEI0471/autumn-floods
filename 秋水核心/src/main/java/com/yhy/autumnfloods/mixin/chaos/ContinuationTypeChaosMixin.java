package com.yhy.autumnfloods.mixin.chaos;

import at.petrak.hexcasting.api.casting.iota.ContinuationIota;
import com.yhy.autumnfloods.chaos.ChaosIota;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "at.petrak.hexcasting.api.casting.iota.ContinuationIota$1", remap = false)
abstract class ContinuationTypeChaosMixin {
    @Inject(method = "deserialize(Lnet/minecraft/nbt/Tag;Lnet/minecraft/server/level/ServerLevel;)Lat/petrak/hexcasting/api/casting/iota/ContinuationIota;",
            at = @At("RETURN"), cancellable = true)
    private void autumnfloods$restoreChaos(Tag tag, ServerLevel level, CallbackInfoReturnable<ContinuationIota> cir) {
        if (((CompoundTag) tag).getBoolean(ChaosIota.TAG)) {
            cir.setReturnValue(new ChaosIota(cir.getReturnValue().getContinuation()));
        }
    }
}
