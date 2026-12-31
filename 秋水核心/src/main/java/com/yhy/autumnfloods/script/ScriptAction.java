package com.yhy.autumnfloods.script;

import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.OperationResult;
import at.petrak.hexcasting.api.casting.eval.sideeffects.EvalSound;
import at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.casting.mishaps.Mishap;
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Function;
import dev.latvian.mods.rhino.JavaScriptException;
import dev.latvian.mods.rhino.NativeArray;
import dev.latvian.mods.rhino.Scriptable;
import dev.latvian.mods.rhino.ScriptableObject;
import dev.latvian.mods.rhino.Undefined;
import dev.latvian.mods.rhino.WrappedException;
import dev.latvian.mods.rhino.Wrapper;
import java.util.ArrayList;
import java.util.List;

/**
 * 脚本图案的公共适配层。body(stack, env, img, cont) 返回副作用数组、
 * {newCont, sideEffects, newImage, opsConsumed, sound} 或什么都不返回。
 */
final class ScriptAction implements Action {
    private final HexPattern pattern;
    private final String actionId;
    private final Context cx;
    private final Function body;

    ScriptAction(HexPattern pattern, String actionId, Context cx, Function body) {
        this.pattern = pattern;
        this.actionId = actionId;
        this.cx = cx;
        this.body = body;
    }

    @Override
    public OperationResult operate(CastingEnvironment env, CastingImage image, SpellContinuation continuation) {
        Scriptable scope = body.getParentScope();
        ScriptStack stack = new ScriptStack(cx, scope, image.getStack());
        Object returned;
        try {
            returned = body.call(cx, scope, scope, new Object[] {stack, Context.javaToJS(cx, env, scope),
                    Context.javaToJS(cx, image, scope), Context.javaToJS(cx, continuation, scope)});
        } catch (JavaScriptException error) {
            if (Wrapper.unwrapped(error.getValue()) instanceof Mishap mishap) {
                return ScriptService.INSTANCE.mishapResult(mishap, pattern, actionId, image, continuation);
            }
            throw error;
        } catch (WrappedException error) {
            // Java 方法抛出的事故会被 Rhino 包一层。
            if (error.getWrappedException() instanceof Mishap mishap) {
                return ScriptService.INSTANCE.mishapResult(mishap, pattern, actionId, image, continuation);
            }
            throw error;
        }

        SpellContinuation next = continuation;
        List<?> effects = List.of();
        CastingImage newImage = null;
        EvalSound sound = HexEvalSounds.NORMAL_EXECUTE;
        long opsConsumed = image.getOpsConsumed() + 1;
        if (returned instanceof NativeArray array) {
            effects = array;
        } else if (returned instanceof Scriptable object) {
            if (property(object, "newCont") instanceof SpellContinuation value) next = value;
            if (property(object, "sideEffects") instanceof List<?> value) effects = value;
            if (property(object, "newImage") instanceof CastingImage value) newImage = value;
            if (property(object, "sound") instanceof EvalSound value) sound = value;
            if (property(object, "opsConsumed") instanceof Number value) opsConsumed = value.longValue();
        }
        if (newImage == null) {
            newImage = image.copy(stack.result(), image.getParenCount(), image.getParenthesized(),
                    image.getEscapeNext(), opsConsumed, image.getUserData());
        }
        List<OperatorSideEffect> sideEffects = new ArrayList<>(effects.size());
        for (Object effect : effects) sideEffects.add((OperatorSideEffect) Wrapper.unwrapped(effect));
        return new OperationResult(newImage, sideEffects, next, sound);
    }

    private Object property(Scriptable object, String name) {
        Object value = ScriptableObject.getProperty(object, name, cx);
        return value == Scriptable.NOT_FOUND || Undefined.isUndefined(value) ? null : Wrapper.unwrapped(value);
    }
}
