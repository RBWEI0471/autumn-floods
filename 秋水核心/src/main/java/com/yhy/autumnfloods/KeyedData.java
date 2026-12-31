package com.yhy.autumnfloods;

import net.minecraft.world.entity.Entity;

/** 按键登记的开关，记在实体的 Forge 数据里；隐身、飞行、施法距离共用。 */
public final class KeyedData {
    private KeyedData() {}

    /** 原先没有这个键时返回 true。 */
    public static boolean add(Entity entity, String root, String key) {
        var data = entity.getPersistentData();
        var keys = data.getCompound(root);
        boolean added = !keys.contains(key);
        keys.putBoolean(key, true);
        data.put(root, keys);
        return added;
    }

    public static boolean remove(Entity entity, String root, String key) {
        var data = entity.getPersistentData();
        var keys = data.getCompound(root);
        if (!keys.contains(key)) return false;
        keys.remove(key);
        if (keys.isEmpty()) data.remove(root);
        return true;
    }

    public static boolean has(Entity entity, String root, String key) {
        return entity.getPersistentData().getCompound(root).contains(key);
    }

    public static boolean any(Entity entity, String root) {
        return entity.getPersistentData().contains(root);
    }
}
