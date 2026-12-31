package com.yhy.autumnfloods.avada;

import cpw.mods.modlauncher.Launcher;
import cpw.mods.modlauncher.api.TypesafeMap;
import java.util.function.BiConsumer;
import org.objectweb.asm.tree.ClassNode;

public final class AvadaLoaderLink {
    private AvadaLoaderLink() {}

    public static BiConsumer<ClassNode, Boolean> weaver() {
        var blackboard = Launcher.INSTANCE.blackboard();
        TypesafeMap.Key<BiConsumer<ClassNode, Boolean>> key =
                TypesafeMap.Key.getOrCreate(blackboard, "autumnfloods.avada.whiteboard", BiConsumer.class);
        return blackboard.get(key).orElse(null);
    }
}
