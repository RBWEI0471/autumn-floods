package com.yhy.autumnfloods.hex;

import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.OperationResult;
import at.petrak.hexcasting.api.casting.eval.ParenthesizedOperationResult;
import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.casting.mishaps.Mishap;
import at.petrak.hexcasting.api.casting.mishaps.MishapNeedsParens;
import at.petrak.hexcasting.common.lib.HexRegistries;
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.RegisterEvent;

/** 内化解引用：只在内省中生效。 */
public final class UnquoteAction implements Action {
    private UnquoteAction() {}

    public static void register(RegisterEvent event) {
        event.register(HexRegistries.ACTION, new ResourceLocation("homo", "unquote"),
                () -> new ActionRegistryEntry(HexPattern.fromAngles("aqqq", HexDir.NORTH_EAST), new UnquoteAction()));
    }

    @Override
    public OperationResult operate(CastingEnvironment env, CastingImage image, SpellContinuation continuation)
            throws Mishap {
        throw new MishapNeedsParens();
    }

    @Override
    public ParenthesizedOperationResult operateInParens(CastingEnvironment env, CastingImage image,
            SpellContinuation continuation, Iota thisIota) throws Mishap {
        return new ParenthesizedOperationResult(QuoteState.unquote(image), List.of(), continuation,
                HexEvalSounds.NORMAL_EXECUTE, ResolvedPatternType.EVALUATED);
    }
}
