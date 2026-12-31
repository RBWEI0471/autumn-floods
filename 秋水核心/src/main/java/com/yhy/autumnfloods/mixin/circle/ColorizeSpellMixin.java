package com.yhy.autumnfloods.mixin.circle;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import com.yhy.autumnfloods.circle.CircleService;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "at.petrak.hexcasting.common.casting.actions.spells.OpColorize$Spell", remap = false)
public abstract class ColorizeSpellMixin {
    @Redirect(method = "cast(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;)V",
            at = @At(value = "INVOKE", target = "Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;withdrawItem(Ljava/util/function/Predicate;IZ)Z"))
    private boolean autumnfloods$withdrawPigment(CastingEnvironment env, Predicate<ItemStack> predicate, int count, boolean actuallyWithdraw) {
        return CircleService.INSTANCE.withdrawPigment(env, predicate, count, actuallyWithdraw);
    }
}
