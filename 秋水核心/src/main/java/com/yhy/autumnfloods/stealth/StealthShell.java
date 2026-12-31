package com.yhy.autumnfloods.stealth;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.ITeleporter;
import java.util.Set;

/**
 * 深层玩家的实体 iota 交出的空壳：不加入世界，全服一个。固定在主世界建筑高度之下（范围检查失败），
 * 又在可生成坐标之内（超出时传送类图案会变成内部错误）；移动、传送、受击一律无效。
 * 类型借用 marker：注册表冻结后不能新建实体类型。
 */
public final class StealthShell extends Entity {
    private static final double DEPTH = -1_000_000;
    private static StealthShell instance;

    private StealthShell(ServerLevel level) {
        super(EntityType.MARKER, level);
        // 构造器与本类的移动方法都不能用来定位。
        setPosRaw(0, DEPTH, 0);
        setBoundingBox(makeBoundingBox());
        setOldPosAndRot();
    }

    public static StealthShell get(MinecraftServer server) {
        if (instance == null || instance.getServer() != server) instance = new StealthShell(server.overworld());
        return instance;
    }

    static void clear() {
        instance = null;
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    // 写进去的数据不保留。
    @Override public CompoundTag getPersistentData() { return new CompoundTag(); }

    @Override public void setPos(double x, double y, double z) {}
    @Override public void moveTo(double x, double y, double z, float yRot, float xRot) {}
    @Override public void absMoveTo(double x, double y, double z, float yRot, float xRot) {}
    @Override public void absMoveTo(double x, double y, double z) {}
    @Override public void teleportTo(double x, double y, double z) {}
    @Override public boolean teleportTo(ServerLevel level, double x, double y, double z,
            Set<RelativeMovement> relative, float yRot, float xRot) { return false; }
    @Override public void teleportRelative(double x, double y, double z) {}
    @Override public Entity changeDimension(ServerLevel level, ITeleporter teleporter) { return null; }
    @Override public void setDeltaMovement(Vec3 movement) {}
    @Override public void setDeltaMovement(double x, double y, double z) {}
    @Override public void addDeltaMovement(Vec3 movement) {}
    @Override public void push(double x, double y, double z) {}
    @Override public void push(Entity other) {}
    @Override public boolean startRiding(Entity vehicle, boolean force) { return false; }
    @Override public void lookAt(EntityAnchorArgument.Anchor anchor, Vec3 target) {}
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean skipAttackInteraction(Entity attacker) { return true; }
}
