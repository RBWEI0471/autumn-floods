package com.yhy.autumnfloods.mixin.unlock;

import com.yhy.autumnfloods.count.client.CountClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.book.gui.GuiBookCategory;

/** 分类页左页底部写解锁进度。 */
@Mixin(value = GuiBookCategory.class, remap = false)
abstract class GuiBookCategoryNeedMixin {
    @Inject(method = "drawForegroundElements", at = @At("TAIL"))
    private void autumnfloods$need(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks,
            CallbackInfo info) {
        var gui = (GuiBookCategory) (Object) this;
        var category = ((GuiBookCategoryAccess) this).autumnfloods$category();
        var progress = CountClient.progress(category.getId().toString());
        if (progress == null || gui.getSpread() != 0) return;
        var font = Minecraft.getInstance().font;
        var text = Component.translatable("autumnfloods.unlock.progress", progress);
        // 左页：x 从 15 起、宽 116；进度条的位置
        graphics.drawString(font, text, 73 - font.width(text) / 2, 144, gui.book.headerColor, false);
    }
}
