package com.yhy.autumnfloods.visual;

import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.pigment.FrozenPigment;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class VisualService {
    public static final VisualService INSTANCE = new VisualService();

    private VisualService() {}

    /** 在 pos 生成一个默认染色的印象，显示面朝向 facing。 */
    public ImpressionEntity impression(ServerLevel level, Vec3 pos, Vec3 facing, Iota iota) {
        return impression(level, pos, facing, iota, null);
    }

    /** 在 pos 生成一个印象，显示面朝向 facing；pigment 为 null 时用默认染色。 */
    public ImpressionEntity impression(ServerLevel level, Vec3 pos, Vec3 facing, Iota iota, FrozenPigment pigment) {
        Objects.requireNonNull(iota, "印象需要一个 iota");
        ImpressionEntity impression = new ImpressionEntity(VisualRegistry.IMPRESSION.get(), level);
        float yaw = (float) Math.toDegrees(Math.atan2(-facing.x, facing.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(facing.y, facing.horizontalDistance()));
        impression.moveTo(pos.x, pos.y, pos.z, yaw, pitch);
        impression.setIota(iota);
        if (pigment != null) impression.setPigment(pigment);
        level.addFreshEntity(impression);
        return impression;
    }

    public boolean isImpression(Entity entity) {
        return entity instanceof ImpressionEntity;
    }
}
