package com.yhy.autumnfloods.mixin.count;

import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import ram.talia.hexal.common.entities.BaseCastingWisp;

@Mixin(value = BaseCastingWisp.class, remap = false)
public interface WispCasterAccess {
    @Accessor("casterUUID") UUID autumnfloods$casterId();
}
