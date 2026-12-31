package com.yhy.autumnfloods.avada;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

final class AvadaHealth {
    static final float FLOOR = 0.0001f;
    private AvadaHealth() {}

    static void lower(LivingEntity target) {
        float health = target.getHealth();
        if (health <= 0 || !Float.isFinite(health)) return;
        float maximum = target.getMaxHealth();
        var attribute = target.getAttribute(Attributes.MAX_HEALTH);
        if (attribute != null) attribute.setBaseValue(FLOOR);
        target.setHealth(FLOOR);
        if (!hasProbeableHealth(target)) return;

        probeFields(target, maximum);
        var data = target.getEntityData();
        var vanillaHealth = ((AvadaAccess.LivingActions) target).autumnfloods$avadaVanillaHealth();
        for (var slot : ((AvadaAccess.Data) data).autumnfloods$avadaFloatSlots()) {
            if (!hasProbeableHealth(target)) return;
            if (!slot.equals(vanillaHealth))
                probeNumber(target, data.get(slot), maximum, value -> data.set(slot, (float) value));
        }
        if (hasProbeableHealth(target)) {
            // 只读写生物附加数据，CanUpdate 等 Forge 实体开关不在这份 NBT 中。
            var nbt = new CompoundTag();
            target.addAdditionalSaveData(nbt);
            probeCompound(target, nbt, nbt, maximum);
        }
    }

    private static void probeFields(LivingEntity target, float maximum) {
        for (Class<?> type = target.getClass(); type != null && !type.getPackageName().startsWith("net.minecraft.");
             type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!hasProbeableHealth(target)) return;
                if (Modifier.isStatic(field.getModifiers())) continue;
                Class<?> fieldType = field.getType();
                if (fieldType != float.class && fieldType != double.class) continue;
                try {
                    if (!field.trySetAccessible()) continue;
                    probeNumber(target, field.getDouble(target), maximum, value -> setField(target, field, value));
                } catch (IllegalAccessException | RuntimeException error) {
                    AvadaQueue.attemptFailed(target, new IllegalStateException("Cannot probe " + field, error));
                }
            }
        }
    }

    private static void setField(LivingEntity target, Field field, double value) {
        try {
            if (field.getType() == float.class) field.setFloat(target, (float) value);
            else field.setDouble(target, value);
        } catch (IllegalAccessException error) {
            throw new IllegalStateException(field.toString(), error);
        }
    }

    private static void probeCompound(LivingEntity target, CompoundTag root, CompoundTag compound, float maximum) {
        for (String key : compound.getAllKeys()) {
            if (!hasProbeableHealth(target)) return;
            if (root == compound && key.equals("Health")) continue;
            probeTag(target, root, compound.get(key), maximum, update -> compound.put(key, update));
        }
    }

    private static void probeList(LivingEntity target, CompoundTag root, ListTag list, float maximum) {
        for (int index = 0; index < list.size(); index++) {
            if (!hasProbeableHealth(target)) return;
            int slot = index;
            probeTag(target, root, list.get(index), maximum, update -> list.set(slot, update));
        }
    }

    private static void probeTag(LivingEntity target, CompoundTag root, Tag tag, float maximum, Consumer<Tag> write) {
        if (tag instanceof FloatTag value) {
            probeNumber(target, value.getAsDouble(), maximum, next -> {
                write.accept(FloatTag.valueOf((float) next));
                target.readAdditionalSaveData(root);
            });
        } else if (tag instanceof DoubleTag value) {
            probeNumber(target, value.getAsDouble(), maximum, next -> {
                write.accept(DoubleTag.valueOf(next));
                target.readAdditionalSaveData(root);
            });
        } else if (tag instanceof CompoundTag compound) {
            probeCompound(target, root, compound, maximum);
        } else if (tag instanceof ListTag list) {
            probeList(target, root, list, maximum);
        }
    }

    private static boolean hasProbeableHealth(LivingEntity target) {
        float health = target.getHealth();
        return health > FLOOR && Float.isFinite(health);
    }

    private static void probeNumber(LivingEntity target, double original, float maximum, DoubleConsumer write) {
        if (tryValue(target, original, FLOOR, write)) return;
        if (maximum > FLOOR && Float.isFinite(maximum)) tryValue(target, original, maximum, write);
    }

    private static boolean tryValue(LivingEntity target, double original, double value, DoubleConsumer write) {
        if (Double.compare(original, value) == 0) return false;
        float before = target.getHealth();
        if (before <= 0 || !Float.isFinite(before)) return false;
        boolean keep = false;
        try {
            write.accept(value);
            float after = target.getHealth();
            keep = Float.isFinite(after) && after < before;
        } catch (RuntimeException error) {
            AvadaQueue.attemptFailed(target, error);
        } finally {
            if (!keep) write.accept(original);
        }
        return keep;
    }
}
