package com.yhy.autumnfloods.mixin.unlock;

import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.BookPage;

/** {@code getPages()} 只给已解锁的页；这里取全部页。 */
@Mixin(value = BookEntry.class, remap = false)
public interface BookEntryAccess {
    @Accessor("realPages")
    List<BookPage> autumnfloods$allPages();
}
