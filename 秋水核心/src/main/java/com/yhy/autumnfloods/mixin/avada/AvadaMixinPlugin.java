package com.yhy.autumnfloods.mixin.avada;

import com.yhy.autumnfloods.avada.AvadaLoaderLink;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.ext.Extensions;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;

public final class AvadaMixinPlugin implements IMixinConfigPlugin {
    private static final String ENTITY = "net/minecraft/world/entity/";

    @Override
    public void onLoad(String mixinPackage) {
        var weaver = AvadaLoaderLink.weaver();
        if (weaver == null) {
            LogManager.getLogger("AutumnFloods/Whiteboard").warn(
                    "AVADA_WHITEBOARD_DISABLED 秋水核心加载组件未启用，索命第 3 步白板击杀跳过");
        }
        var transformer = (IMixinTransformer) MixinEnvironment.getCurrentEnvironment().getActiveTransformer();
        ((Extensions) transformer.getExtensions()).add(new AvadaExtension(weaver));
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
    @Override public void acceptTargets(Set<String> ownTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo info) {}

    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo info) {}

    private record AvadaExtension(BiConsumer<ClassNode, Boolean> weaver) implements IExtension {
        @Override public boolean checkActive(MixinEnvironment environment) { return true; }

        @Override
        public void preApply(ITargetClassContext context) {
            if (weaver != null) weaver.accept(context.getClassNode(), false);
        }

        @Override
        public void postApply(ITargetClassContext context) {
            ClassNode target = context.getClassNode();
            // 自身类的公开方法要跳过子类覆写且保持原版调用栈，必须用 INVOKESPECIAL；Mixin Invoker 仍走虚调用。
            if (target.name.equals(ENTITY + "LivingEntity")) {
                makeDirect(target, target.name, "autumnfloods$avadaBaseDie",
                        "(Lnet/minecraft/world/damagesource/DamageSource;)V", "die", "m_6667_");
                makeDirect(target, target.name, "autumnfloods$avadaBaseDeathTick", "()V", "tickDeath", "m_6153_");
            }
            if (weaver != null) weaver.accept(target, true);
        }

        @Override public void export(MixinEnvironment environment, String name, boolean force, ClassNode classNode) {}
    }

    private static void makeDirect(ClassNode target, String owner, String bridge, String descriptor,
                                   String mappedName, String runtimeName) {
        if (!owner.equals(target.name)) throw invalid(owner, bridge);
        List<MethodNode> bridges = target.methods.stream()
                .filter(method -> method.name.equals(bridge) && method.desc.equals(descriptor)).toList();
        if (bridges.size() != 1 || (bridges.get(0).access & Opcodes.ACC_PRIVATE) == 0) throw invalid(owner, bridge);

        MethodInsnNode targetCall = null;
        for (var instruction : bridges.get(0).instructions) {
            if (!(instruction instanceof MethodInsnNode call)) continue;
            if (targetCall != null || call.getOpcode() != Opcodes.INVOKEVIRTUAL || call.itf
                    || !owner.equals(call.owner) || !descriptor.equals(call.desc)
                    || !(mappedName.equals(call.name) || runtimeName.equals(call.name))) {
                throw invalid(owner, bridge);
            }
            targetCall = call;
        }
        if (targetCall == null) throw invalid(owner, bridge);
        targetCall.setOpcode(Opcodes.INVOKESPECIAL);
    }

    private static IllegalStateException invalid(String owner, String bridge) {
        return new IllegalStateException("Unexpected Avada bridge " + owner + "." + bridge);
    }
}
