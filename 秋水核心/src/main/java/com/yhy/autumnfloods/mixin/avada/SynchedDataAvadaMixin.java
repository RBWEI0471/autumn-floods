package com.yhy.autumnfloods.mixin.avada;

import com.yhy.autumnfloods.avada.AvadaAccess;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReadWriteLock;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SynchedEntityData.class)
abstract class SynchedDataAvadaMixin implements AvadaAccess.Data {
    @Shadow @Final private Int2ObjectMap<SynchedEntityData.DataItem<?>> itemsById;
    @Shadow @Final private ReadWriteLock lock;

    @Override
    @SuppressWarnings("unchecked")
    public List<EntityDataAccessor<Float>> autumnfloods$avadaFloatSlots() {
        var slots = new ArrayList<EntityDataAccessor<Float>>();
        lock.readLock().lock();
        try {
            for (var item : itemsById.values()) {
                var slot = item.getAccessor();
                if (slot.getSerializer() == EntityDataSerializers.FLOAT)
                    slots.add((EntityDataAccessor<Float>) slot);
            }
        } finally {
            lock.readLock().unlock();
        }
        return slots;
    }
}
