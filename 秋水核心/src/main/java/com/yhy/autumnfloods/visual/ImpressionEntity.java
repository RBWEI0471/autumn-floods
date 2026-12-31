package com.yhy.autumnfloods.visual;

import at.petrak.hexcasting.api.addldata.ADIotaHolder;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.pigment.FrozenPigment;
import at.petrak.hexcasting.forge.cap.HexCapabilities;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.network.NetworkHooks;

/** 印象：实体坐标是显示面中心，朝向记在原版的 yRot、xRot。 */
public final class ImpressionEntity extends Entity {
    private static final EntityDataAccessor<CompoundTag> IOTA =
            SynchedEntityData.defineId(ImpressionEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> PIGMENT =
            SynchedEntityData.defineId(ImpressionEntity.class, EntityDataSerializers.COMPOUND_TAG);

    /** 客户端渲染缓存，数据更新时清空。 */
    Object clientContent;
    FrozenPigment clientPigment;
    /** 客户端画出的内容超出碰撞箱的水平半宽（格），渲染器写入，供剔除用。 */
    float clientHalfWidth;

    private final ADIotaHolder holder = new ADIotaHolder() {
        @Override public CompoundTag readIotaTag() { return getIotaTag(); }
        @Override public boolean writeable() { return true; }
        @Override public boolean writeIota(Iota iota, boolean simulate) {
            if (iota == null) return false;
            if (!simulate) setIota(iota);
            return true;
        }
    };
    private LazyOptional<ADIotaHolder> capability = LazyOptional.of(() -> holder);

    public ImpressionEntity(EntityType<? extends ImpressionEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public void setIota(Iota iota) {
        entityData.set(IOTA, IotaType.serialize(iota));
    }

    public CompoundTag getIotaTag() {
        return entityData.get(IOTA);
    }

    public void setPigment(FrozenPigment pigment) {
        entityData.set(PIGMENT, pigment.serializeToNBT());
    }

    FrozenPigment getPigment() {
        if (clientPigment == null) clientPigment = FrozenPigment.fromNBT(entityData.get(PIGMENT));
        return clientPigment;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(IOTA, new CompoundTag());
        entityData.define(PIGMENT, FrozenPigment.DEFAULT.get().serializeToNBT());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (IOTA.equals(key)) clientContent = null;
        if (PIGMENT.equals(key)) clientPigment = null;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(IOTA, tag.getCompound("iota"));
        entityData.set(PIGMENT, tag.getCompound("pigment"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("iota", getIotaTag());
        tag.put("pigment", entityData.get(PIGMENT));
    }

    @Override
    public void tick() {
        super.tick();
        // 原版实体基类不积分速度；冲量等移动法术靠这里生效，阻力同掉落物。
        Vec3 motion = getDeltaMovement();
        if (!level().isClientSide && motion.lengthSqr() > 1.0E-6) {
            setPos(position().add(motion));
            setDeltaMovement(motion.scale(0.98));
        }
    }

    @Override
    protected AABB makeBoundingBox() {
        double half = getType().getWidth() / 2.0;
        return new AABB(getX() - half, getY() - half, getZ() - half, getX() + half, getY() + half, getZ() + half);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        // 文字可远宽于印象；只沿显示面的横向扩开，避免剔除箱过大。
        double yaw = Math.toRadians(getYRot());
        return getBoundingBox().inflate(0.5 + clientHalfWidth * Math.abs(Math.cos(yaw)), 0.5,
                0.5 + clientHalfWidth * Math.abs(Math.sin(yaw)));
    }

    @Override
    protected float getEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 0;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean ignoreExplosion() {
        return true;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> requested, Direction side) {
        if (requested == HexCapabilities.IOTA) return capability.cast();
        return super.getCapability(requested, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        capability.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        capability = LazyOptional.of(() -> holder);
    }
}
