package com.yhy.autumnfloods.mixin.lightning;

import com.yhy.autumnfloods.lightning.LightningService;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "at.petrak.hexcasting.common.casting.actions.spells.great.OpLightning$Spell", remap = false)
public abstract class LightningSpellMixin {
    @ModifyArg(method = "cast(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addWithUUID(Lnet/minecraft/world/entity/Entity;)Z", remap = true))
    private Entity autumnfloods$markSpellLightning(Entity bolt) {
        LightningService.INSTANCE.markSpell(bolt);
        return bolt;
    }
}
