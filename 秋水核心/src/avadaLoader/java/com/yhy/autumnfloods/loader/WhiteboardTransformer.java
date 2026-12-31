package com.yhy.autumnfloods.loader;

import cpw.mods.modlauncher.api.ITransformer;
import cpw.mods.modlauncher.api.ITransformerVotingContext;
import cpw.mods.modlauncher.api.TransformerVoteResult;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.minecraftforge.fml.loading.FMLLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

final class WhiteboardTransformer implements ITransformer<ClassNode>, Opcodes {
    private static final Logger LOGGER = LogManager.getLogger("AutumnFloods/Whiteboard");
    private static final String FLAG = "autumnfloods$avadaWhiteboardActive";
    private static final String MARKER = "autumnfloods$avadaWhiteboardOwner";
    private static final String MARKER_DESC = "()Ljava/lang/Class;";
    private static final String DAMAGE = "Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String REMOVAL = "Lnet/minecraft/world/entity/Entity$RemovalReason;";
    private static final Map<String, String> METHODS = signatures();

    private final Set<String> skipped = ConcurrentHashMap.newKeySet();
    private volatile LivingClassIndex index;

    private static Map<String, String> signatures() {
        var map = new LinkedHashMap<String, String>();
        mark(map, "getHealth", "m_21223_", "()F");
        mark(map, "getMaxHealth", "m_21233_", "()F");
        mark(map, "setHealth", "m_21153_", "(F)V");
        mark(map, "isAlive", "m_6084_", "()Z");
        mark(map, "isDeadOrDying", "m_21224_", "()Z");
        mark(map, "hurt", "m_6469_", "(" + DAMAGE + "F)Z");
        mark(map, "actuallyHurt", "m_6475_", "(" + DAMAGE + "F)V");
        mark(map, "isInvulnerableTo", "m_6673_", "(" + DAMAGE + ")Z");
        mark(map, "die", "m_6667_", "(" + DAMAGE + ")V");
        mark(map, "kill", "m_6074_", "()V");
        mark(map, "remove", "m_142687_", "(" + REMOVAL + ")V");
        mark(map, "setRemoved", "m_142467_", "(" + REMOVAL + ")V");
        mark(map, "tick", "m_8119_", "()V");
        mark(map, "baseTick", "m_6075_", "()V");
        mark(map, "tickDeath", "m_6153_", "()V");
        return Map.copyOf(map);
    }

    private static void mark(Map<String, String> map, String mapped, String srg, String descriptor) {
        map.put(mapped, descriptor);
        map.put(srg, descriptor);
    }

    @Override
    public Set<Target> targets() {
        var mods = FMLLoader.getLoadingModList();
        if (mods.getModFileById("autumnfloods") == null) {
            LOGGER.warn("AVADA_WHITEBOARD_CORE_MISSING 索命加载组件未找到秋水核心，跳过生物类转换");
            return Set.of();
        }
        long began = System.nanoTime();
        index = new LivingClassIndex(mods, this::skip);
        Set<Target> targets = index.candidates().stream().map(name -> Target.targetClass(name.replace('/', '.')))
                .collect(Collectors.toUnmodifiableSet());
        LOGGER.info("AVADA_WHITEBOARD_REGISTERED 索命白板登记 {} 个生物子类，耗时 {} ms",
                targets.size(), (System.nanoTime() - began) / 1_000_000);
        return targets;
    }

    @Override
    public TransformerVoteResult castVote(ITransformerVotingContext context) { return TransformerVoteResult.YES; }

    @Override
    public ClassNode transform(ClassNode node, ITransformerVotingContext context) {
        tryApply(node, true);
        return node;
    }

    void mixin(ClassNode node, boolean after) {
        var classes = index;
        if (classes == null) return;
        if (after && node.name.startsWith("net/minecraft/") && classes.canReceiveWhiteboard(node))
            VanillaInjectionGuards.apply(node, classes);
        if (!classes.candidates().contains(node.name)) return;
        tryApply(node, after);
    }

    private void tryApply(ClassNode node, boolean weave) {
        if (skipped.contains(node.name)) return;
        try {
            if (weave) apply(node);
            else strip(node);
        } catch (RuntimeException | LinkageError error) {
            // 别的模组的子类改不动就保持原样，这个类不用白板。
            node.methods.removeIf(method -> ownMarker(node, method));
            skip(node.name, error);
        }
    }

    private void skip(String name, Throwable error) {
        if (skipped.add(name)) LOGGER.warn("AVADA_WHITEBOARD_SKIPPED 索命白板跳过 {}：{}", name, error.toString());
    }

    private void apply(ClassNode node) {
        var methods = new ArrayList<MethodNode>();
        for (MethodNode method : node.methods) {
            if (method.name.equals(MARKER) && method.desc.equals(MARKER_DESC))
                throw new IllegalStateException("unexpected activation marker");
            if (!method.desc.equals(METHODS.get(method.name)) || (method.access & ACC_ABSTRACT) != 0) {
                methods.add(method);
                continue;
            }
            if ((method.access & (ACC_NATIVE | ACC_PRIVATE | ACC_STATIC)) != 0
                    || !index.hasConcreteSuper(node, method.name, method.desc)) {
                throw new IllegalStateException("no executable superclass path for " + method.name + method.desc);
            }
            var edited = copy(method);
            edited.instructions.insert(prefix(node, method));
            edited.maxStack = Math.max(edited.maxStack, Type.getArgumentsAndReturnSizes(edited.desc) >> 2);
            methods.add(edited);
        }
        methods.add(marker(node));
        // 预先序列化可发现方法尺寸溢出，ClassWriter(0) 不求通用父类也不定义任何游戏类。
        var checked = new ClassNode();
        node.accept(checked);
        checked.methods = methods;
        var writer = new ClassWriter(0);
        checked.accept(writer);
        writer.toByteArray();
        node.methods = methods;
    }

    private static void strip(ClassNode node) {
        if (node.methods.stream().noneMatch(method -> ownMarker(node, method))) return;
        var methods = new ArrayList<MethodNode>();
        for (MethodNode method : node.methods) {
            if (ownMarker(node, method)) continue;
            if (!hasGuard(method)) {
                methods.add(method);
                continue;
            }
            var edited = copy(method);
            var actual = edited.instructions.getFirst();
            var jump = actual == null || actual.getNext() == null ? null : actual.getNext().getNext();
            if (!(jump instanceof JumpInsnNode entry)) throw new IllegalStateException("invalid whiteboard guard");
            var owned = new ArrayList<AbstractInsnNode>();
            for (AbstractInsnNode expected : prefix(node, edited)) {
                if (!matches(actual, expected, entry.label)) throw new IllegalStateException("changed whiteboard guard");
                owned.add(actual);
                actual = actual.getNext();
            }
            for (var instruction : owned) edited.instructions.remove(instruction);
            methods.add(edited);
        }
        node.methods = methods;
    }

    private static boolean hasGuard(MethodNode method) {
        for (var instruction : method.instructions) {
            if (instruction instanceof FieldInsnNode field && field.getOpcode() == GETFIELD
                    && field.owner.equals(LivingClassIndex.LIVING) && field.name.equals(FLAG) && field.desc.equals("Z"))
                return true;
        }
        return false;
    }

    private static boolean matches(AbstractInsnNode actual, AbstractInsnNode expected, LabelNode continuation) {
        if (actual == null || actual.getOpcode() != expected.getOpcode()) return false;
        if (expected instanceof VarInsnNode v) return actual instanceof VarInsnNode a && a.var == v.var;
        if (expected instanceof FieldInsnNode f)
            return actual instanceof FieldInsnNode a && a.owner.equals(f.owner) && a.name.equals(f.name) && a.desc.equals(f.desc);
        if (expected instanceof MethodInsnNode m)
            return actual instanceof MethodInsnNode a && a.owner.equals(m.owner) && a.name.equals(m.name)
                    && a.desc.equals(m.desc) && a.itf == m.itf;
        if (expected instanceof JumpInsnNode) return actual instanceof JumpInsnNode a && a.label == continuation;
        if (expected instanceof LabelNode) return actual == continuation;
        if (expected instanceof FrameNode f) return actual instanceof FrameNode a && a.type == f.type;
        return actual instanceof InsnNode;
    }

    private static InsnList prefix(ClassNode node, MethodNode method) {
        var continuation = new LabelNode();
        var code = new InsnList();
        code.add(new VarInsnNode(ALOAD, 0));
        code.add(new FieldInsnNode(GETFIELD, LivingClassIndex.LIVING, FLAG, "Z"));
        code.add(new JumpInsnNode(IFEQ, continuation));
        code.add(new VarInsnNode(ALOAD, 0));
        int local = 1;
        for (Type arg : Type.getArgumentTypes(method.desc)) {
            code.add(new VarInsnNode(arg.getOpcode(ILOAD), local));
            local += arg.getSize();
        }
        code.add(new MethodInsnNode(INVOKESPECIAL, node.superName, method.name, method.desc, false));
        code.add(new InsnNode(Type.getReturnType(method.desc).getOpcode(IRETURN)));
        code.add(continuation);
        code.add(entryFrame(node, method));
        code.add(new InsnNode(NOP));
        return code;
    }

    static FrameNode entryFrame(ClassNode node, MethodNode method) {
        for (var instruction : method.instructions) {
            if (instruction instanceof FrameNode frame && frame.type == F_NEW) {
                var locals = new ArrayList<Object>();
                locals.add(node.name);
                for (Type argument : Type.getArgumentTypes(method.desc)) {
                    locals.add(switch (argument.getSort()) {
                        case Type.FLOAT -> FLOAT;
                        case Type.DOUBLE -> DOUBLE;
                        case Type.LONG -> LONG;
                        case Type.OBJECT -> argument.getInternalName();
                        case Type.ARRAY -> argument.getDescriptor();
                        default -> INTEGER;
                    });
                }
                return new FrameNode(F_NEW, locals.size(), locals.toArray(), 0, null);
            }
        }
        return new FrameNode(F_SAME, 0, null, 0, null);
    }

    private static MethodNode copy(MethodNode method) {
        var target = new MethodNode(ASM9, method.access, method.name, method.desc, method.signature,
                method.exceptions.toArray(String[]::new));
        method.accept(target);
        return target;
    }

    private static MethodNode marker(ClassNode node) {
        var marker = new MethodNode(ACC_PUBLIC | ACC_SYNTHETIC, MARKER, MARKER_DESC, null, null);
        LabelNode incomplete = null;
        if (!node.superName.startsWith("net/minecraft/")) {
            // 自己改成功还不够，父类没有标记的话，仍会跑到没改过的覆写。
            incomplete = new LabelNode();
            marker.instructions.add(new VarInsnNode(ALOAD, 0));
            marker.instructions.add(new MethodInsnNode(INVOKESPECIAL, node.superName, MARKER, MARKER_DESC, false));
            marker.instructions.add(new LdcInsnNode(Type.getObjectType(node.superName)));
            marker.instructions.add(new JumpInsnNode(IF_ACMPNE, incomplete));
        }
        marker.instructions.add(new LdcInsnNode(Type.getObjectType(node.name)));
        marker.instructions.add(new InsnNode(ARETURN));
        if (incomplete != null) {
            marker.instructions.add(incomplete);
            marker.instructions.add(new FrameNode(F_SAME, 0, null, 0, null));
            marker.instructions.add(new InsnNode(ACONST_NULL));
            marker.instructions.add(new InsnNode(ARETURN));
        }
        marker.maxStack = incomplete == null ? 1 : 2;
        marker.maxLocals = 1;
        return marker;
    }

    private static boolean ownMarker(ClassNode node, MethodNode method) {
        if (!method.name.equals(MARKER) || !method.desc.equals(MARKER_DESC) || (method.access & ACC_SYNTHETIC) == 0)
            return false;
        for (var instruction : method.instructions) {
            if (instruction instanceof LdcInsnNode constant && Type.getObjectType(node.name).equals(constant.cst)
                    && constant.getNext() != null && constant.getNext().getOpcode() == ARETURN)
                return true;
        }
        return false;
    }
}
