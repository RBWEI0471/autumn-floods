package com.yhy.autumnfloods.mixin.addonbook;

import com.yhy.autumnfloods.addonbook.AddonLinks;
import com.yhy.autumnfloods.unlock.LockedLinks;
import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.patchouli.client.book.text.BookTextParser;
import vazkii.patchouli.client.book.text.SpanState;

@Mixin(value = BookTextParser.class, remap = false)
abstract class BookTextParserMixin {
    @ModifyVariable(method = "lookupFunctionProcessor", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private static String autumnfloods$addonLink(String command, String original, SpanState state) {
        return AddonLinks.rewrite(command, state);
    }

    @Inject(method = "lookupFunctionProcessor", at = @At("RETURN"), require = 1)
    private static void autumnfloods$hexFallback(String command, SpanState state,
            CallbackInfoReturnable<Optional<String>> info) {
        AddonLinks.fallback(command, state);
        LockedLinks.apply(command, state);
    }
}
