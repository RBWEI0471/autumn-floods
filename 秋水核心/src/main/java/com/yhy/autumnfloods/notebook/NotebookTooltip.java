package com.yhy.autumnfloods.notebook;

import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.common.items.storage.ItemSpellbook;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class NotebookTooltip {
    private NotebookTooltip() {}

    /** 排在脚本改写手册名称的提示之后，只在末尾追加当前页。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (!NotebookService.INSTANCE.isNotebook(stack) || ItemSpellbook.arePagesEmpty(stack)) return;
        var page = ItemSpellbook.getPage(stack, 1);
        event.getToolTip().add(Component.translatable("hexcasting.tooltip.spellbook.page",
                Component.literal(String.valueOf(page)).withStyle(ChatFormatting.WHITE),
                Component.literal(String.valueOf(ItemSpellbook.highestPage(stack))).withStyle(ChatFormatting.WHITE))
                .withStyle(ChatFormatting.GRAY));
        var holder = IXplatAbstractions.INSTANCE.findDataHolder(stack);
        var tag = holder == null ? null : holder.readIotaTag();
        if (tag != null) event.getToolTip().add(IotaType.getDisplay(tag));
    }
}
