package com.yhy.autumnfloods.editor;

import com.yhy.autumnfloods.notebook.NotebookService;
import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 编辑器的入口：主手拿着秋水手册时潜行右击（空气或方块）打开编辑器，不翻开手册；不潜行仍照常翻手册。
 *
 * <p>手册的界面是客户端在物品使用时直接打开的，要在那之前拦下，所以两端都在最高优先级取消这次右击。
 * 只有客户端那份会通知服务端，服务端复核玩家确实潜行并拿着手册后才开编辑器，不会因主副手各触发一次而开两遍，
 * 取消右击也避免了对方块的交互。
 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class EditorEntry {

    private EditorEntry() {}

    private static boolean armed(Player player, InteractionHand hand, ItemStack stack) {
        return hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown() && NotebookService.INSTANCE.isNotebook(stack);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void air(PlayerInteractEvent.RightClickItem event) {
        intercept(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void block(PlayerInteractEvent.RightClickBlock event) {
        intercept(event);
    }

    private static void intercept(PlayerInteractEvent event) {
        if (!armed(event.getEntity(), event.getHand(), event.getItemStack())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide()) EditorNetwork.openFromManual();
    }

    /** 客户端通知后由服务端复核再开。 */
    static void open(ServerPlayer player) {
        if (player.isAlive() && armed(player, InteractionHand.MAIN_HAND, player.getMainHandItem()))
            EditorService.INSTANCE.open(player);
    }
}
