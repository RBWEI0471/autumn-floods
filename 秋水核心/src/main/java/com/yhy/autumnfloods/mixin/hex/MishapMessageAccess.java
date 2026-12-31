package com.yhy.autumnfloods.mixin.hex;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.mishaps.Mishap;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = Mishap.class, remap = false)
public interface MishapMessageAccess {
    @Invoker("errorMessage") Component af$errorMessage(CastingEnvironment env, Mishap.Context ctx);
}
