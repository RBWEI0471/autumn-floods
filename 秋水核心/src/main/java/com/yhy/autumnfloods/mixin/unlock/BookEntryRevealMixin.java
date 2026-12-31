package com.yhy.autumnfloods.mixin.unlock;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.patchouli.client.base.ClientAdvancements;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.common.book.Book;

/**
 * 条目字段 {@code autumnfloods:reveal}：该进度完成前按 secret 条目处理（不出现，也不显示锁），
 * 完成后按普通条目处理，{@code advancement} 未完成时显示为锁着。
 */
@Mixin(value = BookEntry.class, remap = false)
abstract class BookEntryRevealMixin {
    @Unique
    private String autumnfloods$reveal;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void autumnfloods$readReveal(JsonObject root, ResourceLocation id, Book book, String addedBy,
            CallbackInfo info) {
        autumnfloods$reveal = GsonHelper.getAsString(root, "autumnfloods:reveal", null);
    }

    @Inject(method = "isSecret", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$unrevealed(CallbackInfoReturnable<Boolean> info) {
        if (autumnfloods$reveal != null && !ClientAdvancements.hasDone(autumnfloods$reveal))
            info.setReturnValue(true);
    }
}
