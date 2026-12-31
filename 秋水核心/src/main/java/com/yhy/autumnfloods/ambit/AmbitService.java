package com.yhy.autumnfloods.ambit;

import com.yhy.autumnfloods.KeyedData;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent;
import net.minecraft.world.entity.LivingEntity;

public final class AmbitService {
    public static final AmbitService INSTANCE = new AmbitService();

    private AmbitService() {}

    private static final String EXTENDED = "autumnfloods:ambit_extended";

    /** 以 key 让该实体自身施法的距离不再受限，保持到撤销或实体死亡。世界边界、建筑高度和区块加载照常。 */
    public void extend(LivingEntity entity, String key) {
        KeyedData.add(entity, EXTENDED, key);
    }

    public void retract(LivingEntity entity, String key) {
        KeyedData.remove(entity, EXTENDED, key);
    }

    public boolean isExtended(LivingEntity entity, String key) {
        return KeyedData.has(entity, EXTENDED, key);
    }

    public boolean isExtended(LivingEntity entity) {
        return KeyedData.any(entity, EXTENDED);
    }

    /** 本次施法的坐标不再受建筑高度和世界边界限制，随施法环境结束。 */
    public void liftWorldBounds(CastingEnvironment env) {
        env.addExtension(WorldBoundsLift.INSTANCE);
    }

    public boolean isWorldBoundsLifted(CastingEnvironment env) {
        return env.getExtension(WorldBoundsLift.KEY) != null;
    }

    /**
     * 本次施法执行中，只给坐标、不给维度的实体移动一律落到施法世界的对应坐标，随施法环境结束。
     * 指定维度的移动不受影响。
     */
    public void gatherMoves(CastingEnvironment env) {
        env.addExtension(MoveGather.INSTANCE);
    }

    public boolean isGatheringMoves(CastingEnvironment env) {
        return env.getExtension(MoveGather.KEY) != null;
    }

    private static final class MoveGather implements CastingEnvironmentComponent {
        static final CastingEnvironmentComponent.Key<MoveGather> KEY = new CastingEnvironmentComponent.Key<>() {};
        static final MoveGather INSTANCE = new MoveGather();

        @Override
        public CastingEnvironmentComponent.Key<?> getKey() {
            return KEY;
        }
    }

    private static final class WorldBoundsLift implements CastingEnvironmentComponent {
        static final CastingEnvironmentComponent.Key<WorldBoundsLift> KEY = new CastingEnvironmentComponent.Key<>() {};
        static final WorldBoundsLift INSTANCE = new WorldBoundsLift();

        @Override
        public CastingEnvironmentComponent.Key<?> getKey() {
            return KEY;
        }
    }
}
