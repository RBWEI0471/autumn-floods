package com.yhy.autumnfloods.loader;

import cpw.mods.modlauncher.Launcher;
import cpw.mods.modlauncher.api.IEnvironment;
import cpw.mods.modlauncher.api.ITransformationService;
import cpw.mods.modlauncher.api.ITransformer;
import cpw.mods.modlauncher.api.TypesafeMap;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import org.objectweb.asm.tree.ClassNode;

public final class AvadaLoadingService implements ITransformationService {
    private static final String KEY = "autumnfloods.avada.whiteboard";
    private final WhiteboardTransformer transformer = new WhiteboardTransformer();

    @Override public String name() { return "autumnfloods_loader"; }

    @Override
    public void initialize(IEnvironment environment) {
        var blackboard = Launcher.INSTANCE.blackboard();
        TypesafeMap.Key<BiConsumer<ClassNode, Boolean>> key =
                TypesafeMap.Key.getOrCreate(blackboard, KEY, BiConsumer.class);
        blackboard.computeIfAbsent(key, unused -> transformer::mixin);
    }

    @Override public void onLoad(IEnvironment environment, Set<String> otherServices) {}
    @Override public List<ITransformer> transformers() { return List.of(transformer); }
}
