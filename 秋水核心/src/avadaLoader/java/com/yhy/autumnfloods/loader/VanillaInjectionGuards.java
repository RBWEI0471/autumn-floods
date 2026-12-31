package com.yhy.autumnfloods.loader;

import java.util.List;
import java.util.Set;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.GeneratorAdapter;
import org.objectweb.asm.commons.Method;
import org.objectweb.asm.tree.*;

/** 在 Mixin 完成合并后，从实际来源类核对注入类型，再选择有原版等价行为的返回值。 */
final class VanillaInjectionGuards implements Opcodes {
    private static final String MERGED = "Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;";
    private static final String INJECTION = "Lorg/spongepowered/asm/mixin/injection/";
    private static final String EXTRAS = "Lcom/llamalad7/mixinextras/injector/";
    private static final Set<String> IDENTITY = Set.of(INJECTION + "ModifyVariable;",
            INJECTION + "ModifyConstant;", EXTRAS + "ModifyExpressionValue;", EXTRAS + "ModifyReturnValue;");
    private static final Type OPERATION = Type.getObjectType("com/llamalad7/mixinextras/injector/wrapoperation/Operation");
    private static final Type OBJECT = Type.getType(Object.class);
    private static final Method CALL = new Method("call", "([Ljava/lang/Object;)Ljava/lang/Object;");
    private static final String WHITEBOARD = "com/yhy/autumnfloods/avada/AvadaWhiteboard";

    private VanillaInjectionGuards() {}

    static void apply(ClassNode node, LivingClassIndex classes) {
        for (MethodNode method : node.methods) {
            if ((method.access & (ACC_STATIC | ACC_ABSTRACT | ACC_NATIVE)) != 0) continue;
            String origin = source(method.visibleAnnotations);
            if (origin == null || origin.startsWith("com.yhy.autumnfloods.")) continue;
            var original = classes.header(origin.replace('.', '/'));
            if (original == null) continue;
            Type result = Type.getReturnType(method.desc);
            var arguments = Type.getArgumentTypes(method.desc);
            var bypass = continuation(original, method, arguments, result);
            if (bypass == null) continue;
            var code = new InsnList();
            var runHandler = new LabelNode();
            code.add(new VarInsnNode(ALOAD, 0));
            code.add(new MethodInsnNode(INVOKESTATIC, WHITEBOARD, "active", "(Ljava/lang/Object;)Z", false));
            code.add(new JumpInsnNode(IFEQ, runHandler));
            code.add(bypass);
            code.add(runHandler);
            code.add(WhiteboardTransformer.entryFrame(node, method));
            code.add(new InsnNode(NOP));
            method.instructions.insert(code);
            method.maxStack = Math.max(method.maxStack, 8);
            LogManager.getLogger("AutumnFloods/Whiteboard").debug("AVADA_MIXIN_GUARD {} {}{} {}",
                    node.name, method.name, method.desc, origin);
        }
    }

    private static InsnList continuation(ClassNode original, MethodNode merged, Type[] args, Type result) {
        MethodNode source = null;
        for (var candidate : original.methods) {
            if (!merged.name.endsWith("$" + candidate.name) || !merged.desc.equals(candidate.desc)) continue;
            if (source == null || candidate.name.length() > source.name.length()) source = candidate;
        }
        if (source == null || source.visibleAnnotations == null) return null;
        for (var annotation : source.visibleAnnotations) {
            var sink = new MethodNode();
            var code = new GeneratorAdapter(sink, merged.access, merged.name, merged.desc);
            if ((INJECTION + "Inject;").equals(annotation.desc) || (INJECTION + "ModifyArgs;").equals(annotation.desc)) {
                if (!result.equals(Type.VOID_TYPE)) continue;
            } else if ((INJECTION + "ModifyArg;").equals(annotation.desc)) {
                // 多参数处理器的第一项未必是被修改的参数。只有单参或声明了明确位置才可还原。
                int slot = args.length == 1 ? 0 : integerValue(annotation, "index", -1);
                if (slot < 0 || slot >= args.length || !result.equals(args[slot])) continue;
                code.loadArg(slot);
            } else if (IDENTITY.contains(annotation.desc) && args.length > 0 && result.equals(args[0])) {
                code.loadArg(0);
            } else if ((EXTRAS + "WrapWithCondition;").equals(annotation.desc)
                    || (EXTRAS + "v2/WrapWithCondition;").equals(annotation.desc)) {
                if (!result.equals(Type.BOOLEAN_TYPE)) continue;
                code.push(true);
            } else if ((EXTRAS + "wrapoperation/WrapOperation;").equals(annotation.desc)
                    || (EXTRAS + "wrapmethod/WrapMethod;").equals(annotation.desc)) {
                int operation = java.util.Arrays.asList(args).indexOf(OPERATION);
                if (operation < 0) continue;
                // Operation 保存原指令及内层包装；只传操作数，后面的外层方法参数和捕获局部量不参与。
                code.loadArg(operation);
                code.push(operation);
                code.newArray(OBJECT);
                for (int i = 0; i < operation; i++) {
                    code.dup();
                    code.push(i);
                    code.loadArg(i);
                    code.valueOf(args[i]);
                    code.arrayStore(OBJECT);
                }
                code.invokeInterface(OPERATION, CALL);
                if (result.equals(Type.VOID_TYPE)) code.pop();
                else code.unbox(result);
            } else continue;
            code.returnValue();
            return sink.instructions;
        }
        return null;
    }

    private static int integerValue(AnnotationNode annotation, String key, int fallback) {
        if (annotation.values != null) {
            for (int i = 0; i < annotation.values.size(); i += 2)
                if (key.equals(annotation.values.get(i))) return (int) annotation.values.get(i + 1);
        }
        return fallback;
    }

    private static String source(List<AnnotationNode> annotations) {
        if (annotations == null) return null;
        for (var annotation : annotations) {
            if (!MERGED.equals(annotation.desc) || annotation.values == null) continue;
            for (int i = 0; i < annotation.values.size(); i += 2)
                if ("mixin".equals(annotation.values.get(i))) return (String) annotation.values.get(i + 1);
        }
        return null;
    }
}
