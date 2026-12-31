package com.yhy.autumnfloods.loader;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

final class LivingClassIndex {
    static final String LIVING = "net/minecraft/world/entity/LivingEntity";
    private static final String MIXIN = "Lorg/spongepowered/asm/mixin/Mixin;";
    private final List<Path> roots = new ArrayList<>();
    private final Map<String, ClassNode> headers = new ConcurrentHashMap<>();
    private final Set<String> candidates;

    private record ClassLocation(String parent, Path root) {}

    LivingClassIndex(LoadingModList modList, BiConsumer<String, Throwable> reportSkip) {
        // 全量索引只在登记期间使用，每个类复用归属 JAR 的根路径。
        Map<String, ClassLocation> locations = new HashMap<>();
        for (var info : modList.getModFiles()) {
            var file = info.getFile();
            Path root = file.getSecureJar().getRootPath();
            roots.add(root);
            for (var type : file.getScanResult().getClasses()) {
                if (type.parent() == null) continue;
                String name = type.clazz().getInternalName();
                locations.putIfAbsent(name, new ClassLocation(type.parent().getInternalName(), root));
            }
        }
        var result = new HashSet<String>();
        Map<String, Boolean> living = new HashMap<>();
        for (var entry : locations.entrySet()) {
            String type = entry.getKey();
            if (type.startsWith("net/minecraft/")) continue;
            try {
                // Mixin 类为了对齐目标也会继承生物类，要排除，不然改写的代码会跟着并进目标。
                if (!isLiving(type, locations, living)) continue;
                var header = headers.computeIfAbsent(type, name -> readHeader(entry.getValue().root().resolve(name + ".class")));
                if (header != null && !declaresMixin(header)) result.add(type);
            } catch (RuntimeException | LinkageError error) {
                reportSkip.accept(type, error);
            }
        }
        candidates = Set.copyOf(result);
    }

    Set<String> candidates() { return candidates; }

    private static boolean declaresMixin(ClassNode header) {
        return (header.invisibleAnnotations != null && header.invisibleAnnotations.stream().anyMatch(a -> MIXIN.equals(a.desc)))
                || (header.visibleAnnotations != null && header.visibleAnnotations.stream().anyMatch(a -> MIXIN.equals(a.desc)));
    }

    private boolean isLiving(String type, Map<String, ClassLocation> locations, Map<String, Boolean> known) {
        var path = new HashSet<String>();
        String current = type;
        while (current != null && !LIVING.equals(current) && !"java/lang/Object".equals(current)
                && !known.containsKey(current)) {
            if (!path.add(current)) return false;
            var location = locations.get(current);
            if (location == null) {
                ClassNode header = header(current);
                current = header == null ? null : header.superName;
            } else {
                current = location.parent();
            }
        }
        boolean result = LIVING.equals(current) || current != null && known.getOrDefault(current, false);
        for (String visited : path) known.putIfAbsent(visited, result);
        return result;
    }

    boolean hasConcreteSuper(ClassNode node, String name, String desc) {
        for (String parent = node.superName; parent != null && !"java/lang/Object".equals(parent);) {
            ClassNode header = header(parent);
            if (header == null) return false;
            for (var method : header.methods) {
                if (!name.equals(method.name) || !desc.equals(method.desc)) continue;
                if ((method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) != 0) return false;
                return (method.access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) != 0
                        || packageName(node.name).equals(packageName(parent));
            }
            parent = header.superName;
        }
        return false;
    }

    boolean canReceiveWhiteboard(ClassNode node) {
        if (node.name.equals("net/minecraft/world/entity/Entity")) return true;
        for (String name = node.name; name != null && !name.equals("java/lang/Object");) {
            if (name.equals(LIVING)) return true;
            var parent = name.equals(node.name) ? node : header(name);
            name = parent == null ? null : parent.superName;
        }
        return false;
    }

    ClassNode header(String name) {
        return headers.computeIfAbsent(name, this::readHeader);
    }

    private ClassNode readHeader(String name) {
        for (Path root : roots) {
            Path candidate = root.resolve(name + ".class");
            if (Files.isRegularFile(candidate)) return readHeader(candidate);
        }
        return null;
    }

    private static ClassNode readHeader(Path file) {
        try (var stream = Files.newInputStream(file)) {
            var node = new ClassNode();
            new ClassReader(stream).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private static String packageName(String name) {
        int separator = name.lastIndexOf('/');
        return separator < 0 ? "" : name.substring(0, separator);
    }
}
