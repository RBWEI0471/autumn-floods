package com.yhy.autumnfloods.mixin.hurtfeedback;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.yhy.autumnfloods.hurtfeedback.HurtFeedback;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 第一处读无敌帧是判断“掉血了要闪”；让它读到 0，回血的闪烁（第二处）不动
@Mixin(ForgeGui.class)
public abstract class HealthBlinkMixin {
    @ModifyExpressionValue(method = "renderHealth", remap = false, at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/entity/player/Player;invulnerableTime:I", ordinal = 0, remap = true))
    private int autumnfloods$noBlink(int invulnerableTime) {
        return HurtFeedback.muted(Minecraft.getInstance().getCameraEntity()) ? 0 : invulnerableTime;
    }
}
