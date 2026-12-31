package com.yhy.autumnfloods.hurtfeedback;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/** 头戴指定物品的玩家掉血时没有画面颤动、血条闪烁和受伤声；扣血、变红、击退照旧。 */
public final class HurtFeedback {
    private static final TagKey<Item> HEADWEAR = ItemTags.create(new ResourceLocation("autumnfloods", "mutes_hurt_feedback"));

    private HurtFeedback() {}

    public static boolean muted(Entity entity) {
        return entity instanceof Player player && player.getItemBySlot(EquipmentSlot.HEAD).is(HEADWEAR);
    }
}
