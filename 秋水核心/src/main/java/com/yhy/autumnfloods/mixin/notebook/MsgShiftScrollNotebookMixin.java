package com.yhy.autumnfloods.mixin.notebook;

import at.petrak.hexcasting.common.items.storage.ItemSpellbook;
import at.petrak.hexcasting.common.msgs.MsgShiftScrollC2S;
import com.yhy.autumnfloods.notebook.NotebookService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MsgShiftScrollC2S.class, remap = false)
public abstract class MsgShiftScrollNotebookMixin {
    @Inject(method = "handleForHand", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$notebook(ServerPlayer sender, InteractionHand hand, double delta, CallbackInfo callback) {
        if (delta == 0.0) return;
        var stack = sender.getItemInHand(hand);
        if (!NotebookService.INSTANCE.isNotebook(stack)) return;
        var page = NotebookService.INSTANCE.turn(stack, delta < 0.0);
        sender.displayClientMessage(Component.translatable("hexcasting.tooltip.spellbook.page",
                Component.literal(String.valueOf(page)).withStyle(ChatFormatting.WHITE),
                Component.literal(String.valueOf(ItemSpellbook.highestPage(stack))).withStyle(ChatFormatting.WHITE))
                .withStyle(ChatFormatting.GRAY), true);
        callback.cancel();
    }
}
