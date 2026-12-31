package com.yhy.autumnfloods.mixin.spoiler;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.spoiler.client.SpoilerClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vazkii.patchouli.client.book.BookEntry;

/** 临时放开的章节按“进度已完成”判锁；只改第一处 hasDone（锁），不动任务完成判定。 */
@Mixin(value = BookEntry.class, remap = false)
abstract class BookEntrySpoilerMixin {
    @WrapOperation(method = "updateLockStatus", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lvazkii/patchouli/client/base/ClientAdvancements;hasDone(Ljava/lang/String;)Z"))
    private boolean autumnfloods$spoil(String advancement, Operation<Boolean> original) {
        return SpoilerClient.revealed(((BookEntry) (Object) this).getId()) || original.call(advancement);
    }
}
