package com.yhy.autumnfloods.phase;

import net.minecraft.world.entity.Entity;

public final class PhaseService {
    public static final PhaseService INSTANCE = new PhaseService();
    public static final String TAG = "autumnfloods:phasing";
    private PhaseService() {}

    /** 开关咒灵的方块碰撞；标记存在实体数据里，随实体保存。对不走咒灵移动判定的实体没有效果。 */
    public void set(Entity entity, boolean phasing) {
        if (phasing) entity.getPersistentData().putBoolean(TAG, true);
        else entity.getPersistentData().remove(TAG);
        PhaseNetwork.send(entity, phasing);
    }

    public boolean isPhasing(Entity entity) {
        return entity.getPersistentData().getBoolean(TAG);
    }
}
