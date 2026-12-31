package com.yhy.autumnfloods.mixin.effecticons;

import com.yhy.autumnfloods.effecticons.EffectIconColumn;
import java.util.List;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// JEI 按原版右侧位置避让状态效果，改到图标实际所在的左列
@Pseudo // 构建不依赖 JEI
@Mixin(targets="mezz.jei.library.plugins.vanilla.gui.InventoryEffectRendererGuiHandler",remap=false)
public abstract class JeiEffectAreaMixin {
    @Inject(method="getGuiExtraAreas(Lnet/minecraft/client/gui/screens/inventory/EffectRenderingInventoryScreen;)Ljava/util/List;",at=@At("RETURN"),remap=false)
    private void autumnfloods$moveAreas(EffectRenderingInventoryScreen<?> screen,CallbackInfoReturnable<List<Rect2i>> result) {
        int x=EffectIconColumn.x(screen);
        for(Rect2i area:result.getReturnValue())area.setX(x);
    }
}
