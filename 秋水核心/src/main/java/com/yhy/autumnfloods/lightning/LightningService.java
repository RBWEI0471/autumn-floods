package com.yhy.autumnfloods.lightning;

import net.minecraft.world.entity.Entity;

public final class LightningService {
    public static final LightningService INSTANCE = new LightningService();
    private static final String SPELL_TAG = "autumnfloods:spell_lightning";

    private LightningService() {}

    public void markSpell(Entity bolt) { bolt.addTag(SPELL_TAG); }

    public boolean isSpell(Entity bolt) { return bolt.getTags().contains(SPELL_TAG); }
}
