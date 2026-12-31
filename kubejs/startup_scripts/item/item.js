let EquipmentSlot = Java.loadClass("net.minecraft.world.entity.EquipmentSlot")
let AttributeModifier = Java.loadClass("net.minecraft.world.entity.ai.attributes.AttributeModifier")

//质念法杖
ForgeEvents.onEvent('net.minecraftforge.event.ItemAttributeModifierEvent', event => {
    let itemStack = event.getItemStack()
    let slot = event.getSlotType()
    let ModifyUUID = UUID.fromString("550e8400-e29b-41d4-a716-446655440003")
    if (itemStack.getId() == "hexcasting:staff/quenched" && slot == EquipmentSlot.MAINHAND) {
        event.addModifier(
            "minecraft:generic.attack_damage",
            new AttributeModifier(
                ModifyUUID,
                "hammer_damage",
                8,
                AttributeModifier.Operation.ADDITION
            )
        )
        event.addModifier(
            "minecraft:generic.attack_speed",
            new AttributeModifier(
                ModifyUUID,
                "hammer_speed",
                2,
                AttributeModifier.Operation.ADDITION
            )
        )
    }
})

// 法杖剥离生物的 AI；攻击已剥离的生物时索命
let $StaffPartEntity = Java.loadClass('net.minecraftforge.entity.PartEntity')
ForgeEvents.onEvent('net.minecraftforge.event.entity.player.AttackEntityEvent', event => {
    let player = event.getEntity()
    let level = player.level
    if (level.isClientSide() || player.mainHandItem.id !== 'hexcasting:staff/quenched') return
    // 谜底是默认译名本身，只认自定义名：铁砧先改别的再改回才会写入
    let staff = player.mainHandItem
    if (!staff.hasCustomHoverName() || String(staff.hoverName.getString()) !== '质念法杖') return
    let target = event.getTarget()
    if (target instanceof $StaffPartEntity) target = target.getParent()
    if (!(target instanceof Mob) || !target.isAlive()) return
    // 与剥离意识用同一标记，剥离过的生物不能再被它施放
    if (IXplatAbstractions.INSTANCE.isBrainswept(target)) AutumnFloods.avada.kill(player, target, level)
    else {
        IXplatAbstractions.INSTANCE.setBrainsweepAddlData(target)
        global.countStrip(player)
    }
})

// 剥离次数记在玩家身上，法杖剥离和剥离意识都累加，留给骷髅地
global.countStrip = player => {
    let data = player.persistentData
    data.putInt('autumnfloods_strip_count', data.getInt('autumnfloods_strip_count') + 1)
}

//质念透镜
ForgeEvents.onEvent('net.minecraftforge.event.ItemAttributeModifierEvent', event => {
    let itemStack = event.getItemStack()
    let slot = event.getSlotType()
    let ModifyUUID = UUID.fromString("550e8400-e29b-41d4-a716-446655440004")
    if (itemStack.getId() == "hexcasting:lens" && slot == EquipmentSlot.HEAD) {
        event.addModifier(
            "minecraft:generic.armor",
            new AttributeModifier(
                ModifyUUID,
                "lens_armor",
                16,
                AttributeModifier.Operation.ADDITION
            )
        )
        event.addModifier(
            "minecraft:generic.armor_toughness",
            new AttributeModifier(
                ModifyUUID,
                "lens_toughness",
                16,
                AttributeModifier.Operation.ADDITION
            )
        )
        event.addModifier(
            "minecraft:generic.knockback_resistance",
            new AttributeModifier(
                ModifyUUID,
                "lens_knockback",
                1,
                AttributeModifier.Operation.ADDITION
            )
        )
        event.addModifier(
            "hexcasting:ambit_radius",
            new AttributeModifier(
                ModifyUUID,
                "lens_ambit",
                32,
                AttributeModifier.Operation.ADDITION
            )
        )
        event.addModifier(
            "hexcasting:sentinel_radius",
            new AttributeModifier(
                ModifyUUID,
                "lens_sentinel",
                16,
                AttributeModifier.Operation.ADDITION
            )
        )
    }
})

// 书籍免疫列出的伤害，离开火源后的持续燃烧照常结算。
ForgeEvents.onEvent('net.minecraftforge.event.entity.living.LivingAttackEvent', event => {
    if (!event.entity.isPlayer()) return
    if (event.source.getType() == 'fall' || event.source.getType() == 'inWall' || event.source.getType() == 'lava' || event.source.getType() == 'inFire') {
        let player = event.entity
        let mainHand = player.getMainHandItem()
        if (mainHand.id === 'patchouli:guide_book' && mainHand.nbt && mainHand.nbt["patchouli:book"] === "patchouli:autumn_floods") {
            event.setCanceled(true)
        }
    }
})

// 残卷：外观沿用咒法学的故事残卷
StartupEvents.registry('item', event => {
    event.create('remnant').texture('hexcasting:item/lore_fragment').displayName('残卷')
})
