package com.yhy.autumnfloods.hex;

import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.castables.SpecialHandler;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.OperationResult;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.common.lib.HexRegistries;
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.RegisterEvent;

/** 占位：笔顺前缀后的任意合法图形均可作为占位。 */
public final class NoopHandler implements SpecialHandler {
    private static final NoopHandler INSTANCE = new NoopHandler();
    private static final Action ACTION = (env, image, continuation) ->
            new OperationResult(image.withUsedOp(), List.of(), continuation, HexEvalSounds.NORMAL_EXECUTE);

    private NoopHandler() {}

    public static void register(RegisterEvent event) {
        SpecialHandler.Factory<NoopHandler> factory = NoopHandler::tryMatch;
        event.register(HexRegistries.SPECIAL_HANDLER, new ResourceLocation("homo", "noop"), () -> factory);
    }

    private static NoopHandler tryMatch(HexPattern pattern, CastingEnvironment env) {
        return pattern.anglesSignature().startsWith("dade") ? INSTANCE : null;
    }

    @Override
    public Action act() {
        return ACTION;
    }

    @Override
    public Component getName() {
        return Component.translatable("hexcasting.special.homo:noop").withStyle(ChatFormatting.LIGHT_PURPLE);
    }
}
