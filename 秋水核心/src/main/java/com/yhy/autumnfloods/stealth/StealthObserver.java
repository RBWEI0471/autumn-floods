package com.yhy.autumnfloods.stealth;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * 当前正在运算的实体。期间别的隐藏者被问到是否旁观者时答“是”：深层在整个实体运算里生效，
 * 对生物隐藏只在生物思考里生效。只记录服务端线程。
 */
public final class StealthObserver {
    private static Mark current;

    private StealthObserver() {}

    public record Mark(Entity actor, boolean thinking) {}

    /** 返回原标记；调用方在 finally 里交给 restore。 */
    public static Mark enter(Entity actor, boolean thinking) {
        Mark previous = current;
        current = new Mark(actor, thinking);
        return previous;
    }

    public static Mark suspend() {
        Mark previous = current;
        current = null;
        return previous;
    }

    public static void restore(Mark previous) {
        current = previous;
    }

    public static boolean seesAsSpectator(Entity subject) {
        Mark mark = current;
        if (mark == null || mark.actor() == subject || !(subject instanceof LivingEntity)
                || subject.level().isClientSide || !subject.getServer().isSameThread()) return false;
        if (StealthService.INSTANCE.deep(subject)) return true;
        return mark.thinking() && StealthService.INSTANCE.hiddenFromMobs(subject);
    }
}
