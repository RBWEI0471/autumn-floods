package com.yhy.autumnfloods.staff;

import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.common.casting.actions.escaping.OpUndo;
import at.petrak.hexcasting.common.items.ItemStaff;
import at.petrak.hexcasting.common.lib.HexAttributes;
import at.petrak.hexcasting.common.lib.hex.HexActions;
import at.petrak.hexcasting.common.msgs.MsgClearSpiralPatternsS2C;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import org.jetbrains.annotations.Nullable;

/** 法杖界面上不经施法直接改法杖数据：消解一项、整个清空。 */
public final class StaffEdit {
    private StaffEdit() {}

    /** 返回改完后界面应显示的内容；玩家并没有在用法杖时返回 null。 */
    public static @Nullable CompoundTag apply(ServerPlayer player, InteractionHand hand, boolean clear) {
        if (player.isSpectator() || !(player.getItemInHand(hand).getItem() instanceof ItemStaff)
                || player.getAttributeValue(HexAttributes.FEEBLE_MIND) > 0) return null;
        var hex = IXplatAbstractions.INSTANCE;
        if (clear) {
            // 与潜行右键法杖一致
            hex.clearCastingData(player);
            var spirals = new MsgClearSpiralPatternsS2C(player.getUUID());
            hex.sendPacketToPlayer(player, spirals);
            hex.sendPacketTracking(player, spirals);
        } else {
            dispel(player, hand);
        }
        return view(player, hand);
    }

    /** 内省外只弹栈顶；内省中撤内省列表末项，并抹掉最后画的图案。 */
    private static void dispel(ServerPlayer player, InteractionHand hand) {
        var hex = IXplatAbstractions.INSTANCE;
        var image = hex.getStaffcastVM(player, hand).getImage();
        if (image.getParenCount() == 0) {
            var stack = image.getStack();
            if (!stack.isEmpty())
                hex.setStaffcastImage(player,
                        copy(image, List.copyOf(stack.subList(0, stack.size() - 1)), image.getEscapeNext()));
            return;
        }
        // 考察待生效时只撤掉考察
        if (image.getEscapeNext()) {
            hex.setStaffcastImage(player, copy(image, image.getStack(), false));
        } else {
            Iota undo = new PatternIota(HexActions.UNDO.prototype());
            hex.setStaffcastImage(player, OpUndo.INSTANCE.operateInParens(new StaffCastEnv(player, hand), image,
                    SpellContinuation.Done.INSTANCE, undo).getNewImage().withOverriddenUsedOps(0));
        }
        var patterns = new ArrayList<>(hex.getPatternsSavedInUi(player));
        if (!patterns.isEmpty()) patterns.remove(patterns.size() - 1);
        hex.setPatterns(player, patterns);
    }

    private static CastingImage copy(CastingImage image, List<Iota> stack, boolean escapeNext) {
        return image.copy(stack, image.getParenCount(), image.getParenthesized(), escapeNext,
                image.getOpsConsumed(), image.getUserData());
    }

    private static CompoundTag view(ServerPlayer player, InteractionHand hand) {
        var vm = IXplatAbstractions.INSTANCE.getStaffcastVM(player, hand);
        var descriptions = vm.generateDescs();
        var patterns = new ListTag();
        for (var pattern : IXplatAbstractions.INSTANCE.getPatternsSavedInUi(player))
            patterns.add(pattern.serializeToNBT());
        var stack = new ListTag();
        stack.addAll(descriptions.getFirst());
        var view = new CompoundTag();
        view.put("patterns", patterns);
        view.put("stack", stack);
        if (descriptions.getSecond() != null) view.put("ravenmind", descriptions.getSecond());
        view.putInt("parens", vm.getImage().getParenCount());
        return view;
    }
}
