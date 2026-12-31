package com.yhy.autumnfloods.script;

import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.eval.OperationResult;
import at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.casting.mishaps.Mishap;
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds;
import dev.latvian.mods.kubejs.KubeJS;
import dev.latvian.mods.rhino.Function;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public final class ScriptService {
    public static final ScriptService INSTANCE = new ScriptService();

    private ScriptService() {}

    /** 仅供启动脚本在注册图案时调用。 */
    public Action action(HexPattern pattern, String id, Function body) {
        return new ScriptAction(pattern, "homo:" + id, KubeJS.getStartupScriptManager().context, body);
    }

    public OperationResult mishapResult(Mishap mishap, HexPattern pattern, String actionId, CastingImage image,
            SpellContinuation continuation) {
        Component name = Component.translatable("hexcasting.action." + actionId).withStyle(ChatFormatting.AQUA);
        var effect = new OperatorSideEffect.DoMishap(mishap, new Mishap.Context(pattern, name));
        // 发生事故时停止后续执行。
        while (continuation instanceof SpellContinuation.NotDone frame) continuation = frame.getNext();
        return new OperationResult(image.withOverriddenUsedOps(0), List.of(effect), continuation,
                HexEvalSounds.MISHAP);
    }
}
