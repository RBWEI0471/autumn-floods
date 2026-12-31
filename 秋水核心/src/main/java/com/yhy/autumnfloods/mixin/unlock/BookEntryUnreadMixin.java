package com.yhy.autumnfloods.mixin.unlock;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.unlock.ReadPages;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.EntryDisplayState;

/** 秋水手册的感叹号：没读过，或读过之后又多出页。帕秋莉自己只记点开过没有，且各世界共用。 */
@Mixin(value = BookEntry.class, remap = false)
abstract class BookEntryUnreadMixin {
    @Shadow private boolean locked;
    @Shadow @Final private boolean priority;
    @Shadow @Final private int sortnum;

    @WrapMethod(method = "computeReadState")
    private EntryDisplayState autumnfloods$unread(Operation<EntryDisplayState> original) {
        var entry = (BookEntry) (Object) this;
        if (!ReadPages.tracks(entry)) return original.call();
        if (ReadPages.unread(entry)) return EntryDisplayState.UNREAD;
        var state = original.call();
        return state == EntryDisplayState.UNREAD ? EntryDisplayState.NEUTRAL : state;
    }

    // 页的解锁不改条目的锁，帕秋莉不会重算
    @Inject(method = "updateLockStatus", at = @At("RETURN"))
    private void autumnfloods$recount(CallbackInfo info) {
        var entry = (BookEntry) (Object) this;
        if (ReadPages.tracks(entry)) entry.markReadStateDirty();
    }

    // 帕秋莉把没读的排到最前，秋水手册按原定顺序排
    @WrapMethod(method = "compareTo(Lvazkii/patchouli/client/book/BookEntry;)I")
    private int autumnfloods$order(BookEntry other, Operation<Integer> original) {
        var entry = (BookEntry) (Object) this;
        if (!ReadPages.tracks(entry)) return original.call(other);
        var mixed = (BookEntryUnreadMixin) (Object) other;
        if (locked != mixed.locked) return locked ? 1 : -1;
        if (priority != mixed.priority) return priority ? -1 : 1;
        var order = Integer.compare(sortnum, mixed.sortnum);
        return order != 0 ? order : entry.getName().getString().compareTo(other.getName().getString());
    }
}
