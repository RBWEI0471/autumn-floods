//水晶花
ServerEvents.blockLootTables(event => {
    event.addBlock("kubejs:hexmedia", table => {
        table.addPool(pool => {
            pool.rolls = 3
            pool.addCondition({
                condition: "minecraft:block_state_property",
                block: "kubejs:hexmedia",
                properties: { age: "3" }
            })
            pool.addItem("hexcasting:amethyst_dust").weight(3).count([3, 5])
            pool.addItem("minecraft:amethyst_shard").weight(2).count([1, 3])
            pool.addItem("hexcasting:charged_amethyst").weight(1).count([0, 1])
        })
        for (let i = 0; i < 4; i++) {
            table.addPool(pool => {
                pool.rolls = 1
                pool.addCondition({
                    condition: "minecraft:block_state_property",
                    block: "kubejs:hexmedia",
                    properties: { age: i.toString() }
                })
                pool.addItem("kubejs:hexmedia_seed")
            })
        }
    })
})

//猫咪的礼物
ServerEvents.genericLootTables(e=>{
    e.addGeneric("minecraft:gameplay/cat_morning_gift",loot=>{
        loot.addPool(pool=>{
            pool.addItem('minecraft:rabbit_foot').weight(166)
            pool.addItem('minecraft:cod').weight(166)
            pool.addItem('minecraft:golden_apple').weight(166)
            pool.addItem('minecraft:nautilus_shell').weight(166)
            pool.addItem('hexcasting:quenched_allay_shard').weight(166)
            pool.addItem('minecraft:pufferfish').weight(166)
            pool.addItem('hexcasting:creative_unlocker').weight(4)
        })
    })
})

//猪灵交易
ServerEvents.genericLootTables(e=>{
    e.addGeneric("minecraft:gameplay/piglin_bartering",loot=>{
        loot.addPool(pool=>{
            //common
            pool.addItem('minecraft:obsidian').weight(12)
            pool.addItem('minecraft:leather').weight(12)
            pool.addItem('minecraft:gilded_blackstone').weight(12)
            pool.addItem('minecraft:dried_kelp_block').weight(12)
            pool.addItem('minecraft:cooked_porkchop').weight(12)
            pool.addItem('minecraft:charcoal').weight(12)
            pool.addItem('minecraft:quartz').weight(12)
            //rare
            pool.addItem('minecraft:ender_pearl').weight(4)
            pool.addItem('hexcasting:charged_amethyst').weight(4)
            pool.addItem('minecraft:golden_apple').weight(4)
            pool.addItem('minecraft:torchflower_seeds').weight(4)
            pool.addItem('minecraft:crying_obsidian').weight(4)
            pool.addItem('minecraft:blaze_powder').weight(4)
            pool.addItem('minecraft:diamond').weight(4)
            pool.addItem('minecraft:experience_bottle').weight(4)
            //epic
            pool.addItem(Item.of('minecraft:enchanted_book').enchant('minecraft:soul_speed', 3)).weight(1)
            pool.addItem(Item.of('minecraft:enchanted_book').enchant('minecraft:looting', 3)).weight(1)
            pool.addItem(Item.of('minecraft:enchanted_book').enchant('minecraft:fortune', 3)).weight(1)
            pool.addItem(Item.of('minecraft:enchanted_book').enchant('minecraft:mending', 1)).weight(1)
            pool.addItem('hexcasting:quenched_allay_shard').weight(1)
            pool.addItem('kubejs:hexmedia_seed').weight(1)
            pool.addItem('minecraft:shulker_box').weight(1)
            pool.addItem('minecraft:ancient_debris').weight(1)
            pool.addItem('minecraft:wither_skeleton_skull').weight(1)
        })
    })
})

// 宝箱分级
let highTierStructures = [
    'minecraft:nether_bridge',               // 下界要塞
    'minecraft:ancient_city',                // 远古城市
    'minecraft:simple_dungeon',              // 普通地牢
    'minecraft:jungle_temple',               // 丛林神庙
    'minecraft:desert_pyramid',              // 沙漠神殿
    'minecraft:end_city_treasure',           // 末地城
    'minecraft:bastion_treasure',            // 猪灵堡垒奖励
    'minecraft:woodland_mansion',            // 林地府邸
    'minecraft:stronghold_library',          // 要塞图书馆
    'minecraft:buried_treasure',             // 埋藏宝藏
]

let midTierStructures = [
    'minecraft:bastion_hoglin_stable',       // 猪灵堡垒兽棚
    'minecraft:shipwreck_treasure',          // 沉船奖励
    'minecraft:abandoned_mineshaft',         // 废弃矿井
    'minecraft:stronghold_corridor',         // 要塞走廊
    'minecraft:underwater_ruin_big',         // 大型水下废墟
    'minecraft:village/village_weaponsmith', // 村庄武器匠
    'minecraft:village/village_toolsmith',   // 村庄工具匠
    'minecraft:village/village_armorer'      // 村庄盔甲匠
]

let lowTierStructures = [
    'minecraft:bastion_bridge',              // 猪灵堡垒桥梁
    'minecraft:ruined_portal',               // 废弃传送门
    'minecraft:stronghold_crossing',         // 要塞路口
    'minecraft:bastion_other',               // 猪灵堡垒其他
    'minecraft:igloo_chest',                 // 雪屋
    'minecraft:pillager_outpost',            // 掠夺者前哨站
    'minecraft:underwater_ruin_small',       // 小型水下废墟
    'minecraft:village/village_fisher',      // 村庄渔夫
    'minecraft:village/village_shepherd',    // 村庄牧羊人
    'minecraft:village/village_butcher',     // 村庄屠夫
    'minecraft:village/village_tannery',     // 村庄制革厂
    'minecraft:village/village_temple'       // 村庄牧师
]

// 移除全局战利品
LootJS.modifiers(event => {
    let itemsToRemove = [
        //远古杂件
        'hexcasting:ancient_cypher'
    ]
    let modifier = event.addLootTableModifier(/.*/);
    itemsToRemove.forEach(item => {
        modifier.removeLoot(item);
    })
    //不进战利品的卓越卷轴
    let scrollBlacklist = [
        'homo:media'
    ]
    scrollBlacklist.forEach(op => {
        modifier.removeLoot(Item.of('hexcasting:scroll', `{op_id:"${op}"}`).weakNBT())
    })

    // 移除须登记在下面的追加池之前，否则池里的鞍和马铠也会被剥掉。
    let chests = event.addLootTypeModifier(LootType.CHEST)
    let chestRemoved = [
        'minecraft:saddle',
        'minecraft:leather_horse_armor',
        'minecraft:iron_horse_armor',
        'minecraft:golden_horse_armor',
        'minecraft:diamond_horse_armor',
        'minecraft:iron_nugget'
    ]
    chestRemoved.forEach(item => {
        chests.removeLoot(item)
    })

    // 宝箱追加池：等权重抽一件，不受幸运影响。
    let extra = [
        'minecraft:music_disc_relic',
        'minecraft:host_armor_trim_smithing_template',
        'minecraft:shaper_armor_trim_smithing_template',
        'minecraft:wayfinder_armor_trim_smithing_template',
        'minecraft:raiser_armor_trim_smithing_template',
        'minecraft:sniffer_egg',
        'minecraft:saddle',
        'minecraft:leather_horse_armor',
        'minecraft:iron_horse_armor',
        'minecraft:golden_horse_armor',
        'minecraft:diamond_horse_armor'
    ]
    let tiers = [[highTierStructures, 0.5], [midTierStructures, 0.3], [lowTierStructures, 0.15]]
    tiers.forEach(tier => {
        tier[0].forEach(structure => {
            event.addLootTableModifier(structure.replace(':', ':chests/'))
                .randomChance(tier[1])
                .addWeightedLoot(extra.map(item => LootEntry.of(item)))
        })
    })
})

//战利品添加
ServerEvents.chestLootTables(event => {
    let epic = [
        'hexcasting:spellbook',
        'kubejs:hexmedia_seed',
        'hexal:mediafied_storage',
        'minecraft:totem_of_undying',
        'kubejs:remnant'
    ]
    
    let rare = [
        // 宝箱开出的媒质瓶初始充能为容量的一成。
        Item.of('hexcasting:battery', '{"hexcasting:media":6400000L,"hexcasting:start_media":64000000L}'),
        Item.of('minecraft:enchanted_book').enchant('minecraft:mending', 1),
        'minecraft:nether_wart',
        'hexcasting:impetus/redstone',
        'minecraft:torchflower_seeds',
        'minecraft:pitcher_pod'
    ]
    
    let epic_ore = [
        'hexcasting:quenched_allay_shard',
        'minecraft:diamond'
    ]

    let rare_ore = [
        'hexcasting:charged_amethyst',
        'minecraft:ender_pearl',
        'minecraft:gold_ingot',
        'minecraft:slime_ball',
        'minecraft:emerald'
    ]

    let common_ore = [
        'minecraft:copper_ingot',
        'minecraft:iron_ingot',
        'minecraft:amethyst_shard',
        'minecraft:quartz',
        'minecraft:coal'
    ]

    highTierStructures.forEach(structure => {
        event.modify(structure, loot => {
            loot.addPool(pool => {
                epic.forEach(item => {
                    pool.addItem(item, 1, [1, 1])
                })
                pool.rolls = [1, 1]
                pool.bonusRolls = [0, 1]
            })

            loot.addPool(pool => {
                rare.forEach(item => {
                    pool.addItem(item, 2, [2, 3])
                })
                // 空项顶替挪走的残卷，同组其他物品出率不变。
                pool.addEmpty(18)
                pool.rolls = [2, 3]
                pool.bonusRolls = [1, 2]
            })

            loot.addPool(pool => {
                epic_ore.forEach(item => {
                    pool.addItem(item, 1, [3, 5])
                })
                pool.rolls = [3, 5]
                pool.bonusRolls = [2, 3]
            })

            loot.addPool(pool => {
                rare_ore.forEach(item => {
                    pool.addItem(item, 1, [8, 12])
                })
                pool.rolls = [3, 5]
                pool.bonusRolls = [3, 5]
            })
        })
    })

    midTierStructures.forEach(structure => {
        event.modify(structure, loot => {
            loot.addPool(pool => {
                epic.forEach(item => {
                    pool.addItem(item, 1, [0, 1])
                })
                pool.rolls = [0, 1]
                pool.bonusRolls = [0, 1]
            })

            loot.addPool(pool => {
                rare.forEach(item => {
                    pool.addItem(item, 3, [1, 2])
                })
                // 空项顶替挪走的残卷，同组其他物品出率不变。
                pool.addEmpty(27)
                pool.rolls = [1, 2]
                pool.bonusRolls = [1, 2]
            })

            loot.addPool(pool => {
                rare_ore.forEach(item => {
                    pool.addItem(item, 2, [8, 12])
                })
                pool.rolls = [2, 3]
                pool.bonusRolls = [2, 3]
            })

            loot.addPool(pool => {
                common_ore.forEach(item => {
                    pool.addItem(item, 3, [16, 24])
                })
                pool.rolls = [2, 3]
                pool.bonusRolls = [2, 3]
            })
        })
    })

    lowTierStructures.forEach(structure => {
        event.modify(structure, loot => {
            loot.addPool(pool => {
                epic.forEach(item => {
                    pool.addItem(item, 1, [0, 1])
                })
                pool.rolls = [0, 1]
                pool.bonusRolls = [0, 0]
            })

            loot.addPool(pool => {
                rare.forEach(item => {
                    pool.addItem(item, 3, [1, 2])
                })
                // 空项顶替挪走的残卷，同组其他物品出率不变。
                pool.addEmpty(27)
                pool.rolls = [0, 2]
                pool.bonusRolls = [0, 1]
            })

            loot.addPool(pool => {
                common_ore.forEach(item => {
                    pool.addItem(item, 4, [16, 24])
                })
                pool.rolls = [0, 3]
                pool.bonusRolls = [0, 3]
            })
        })
    })
})