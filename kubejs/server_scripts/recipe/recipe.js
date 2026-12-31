// 染色器配方
ServerEvents.recipes(event => {
    let materials = [
        ['red', 'redstone'], ['orange', 'copper_ingot'], ['yellow', 'gold_ingot'],
        ['green', 'emerald'], ['cyan', 'prismarine_crystals'], ['blue', 'lapis_lazuli'],
        ['purple', 'amethyst_shard'], ['white', 'quartz'], ['black', 'coal']
    ]
    for (let [color, material] of materials) {
        event.shaped(Item.of('hexcasting:dye_colorizer_' + color), [' A ', 'ABA', ' A '], {
            A: 'minecraft:' + material,
            B: 'hexcasting:amethyst_dust'
        })
    }
})

//核心的连接与写入
let $RecipeIotaList = Java.loadClass('net.minecraft.nbt.ListTag')

ServerEvents.recipes(e => {
    function convertDataToList(nbt) {
        let data = nbt.getCompound('data')
        let type = data.getString('hexcasting:type')
        if (type === 'hexcasting:list') return data.getList('hexcasting:data', 10)

        let list = new $RecipeIotaList()
        if (type) list.add(data.copy())
        data.putString('hexcasting:type', 'hexcasting:list')
        data.put('hexcasting:data', list)
        nbt.put('data', data)
        return list
    }

    e.shapeless('hexcasting:focus', ['hexcasting:focus']).modifyResult((grid, item) => {
        let { player, width, height } = grid

        let src_item,
            total = width * height
        for (let i = 0; i < total; i++) {
            src_item = grid.get(i)
            if (src_item.id == 'hexcasting:focus') break
        }

        // 无 NBT 的空核心不能连接副手数据。
        let sourceTag = src_item.nbt
        if (sourceTag == null) return item
        item.nbt = sourceTag.copy()
        if (player) {
            let offTag = player.offHandItem.nbt
            if (offTag == null) return item
            let data = offTag.getCompound('data')
            let type = data.getString('hexcasting:type')
            if (type && type !== 'hexcasting:list') {
                convertDataToList(item.nbt).add(data.copy())
            } else {
                let source = type === 'hexcasting:list' ? data.getList('hexcasting:data', 10) : offTag.getList('patterns', 10)
                if (!type && source.isEmpty()) return item
                let result = convertDataToList(item.nbt)
                for (let i = 0; i < source.size(); i++) result.add(source.getCompound(i).copy())
            }
        }

        return item
    })
    
    for (let target_out of ['hexcasting:trinket', 'hexcasting:artifact']) {
        let target = target_out
        e.shapeless(target, [target, 'hexcasting:focus'])
            .modifyResult((grid, item) => {
                let { width, height } = grid
                let focus,
                    original,
                    total = width * height
                for (let i = 0; i < total; i++) {
                    let ii = grid.get(i)
                    if (ii.id == 'hexcasting:focus') focus = ii
                    else if (ii.id == target) original = ii
                }

                item.orCreateTag.merge(original.orCreateTag)
                // 空核心可以清空缀品或造物中原有的图案。
                item.nbt.put('patterns', convertDataToList(focus.orCreateTag.copy()))
                if ((item.nbt['hexcasting:start_media'] || 0) <= 0) {
                    item.nbt.putLong('hexcasting:start_media', 64e4)
                    item.nbt.putLong('hexcasting:media', 0)
                }
                return item
            })
            .keepIngredient('hexcasting:focus')
    }
})

// 配方组和配方移除
//原版配方
ServerEvents.recipes(event => {
    
    //珠宝匠锤
    event.shaped(Item.of('hexcasting:jeweler_hammer', '{Unbreakable:1b}').enchant('minecraft:fortune', 2),
            [
                    ' AB',
                    ' ED',
                    'E  '
            ],
            {
                    B: 'minecraft:flint',
                    D: 'minecraft:leather',
                    A: 'minecraft:iron_ingot',
                    E: 'minecraft:amethyst_shard'
            }
    )
    //钓竿
    event.shaped(
            Item.of('minecraft:fishing_rod').enchant('minecraft:lure', 3),
            [
                    '  A',
                    ' AB',
                    'A B'
            ],
            {
                    A: 'minecraft:stick',
                    B: 'minecraft:string'
            }
    )
    
    //不毁石镐
    event.shaped(
            Item.of('minecraft:stone_pickaxe', '{Unbreakable:1b}').enchant('minecraft:silk_touch', 1),
            [
                    'AAA',
                    ' B ',
                    ' B '
            ],
            {
                    A: 'hexcasting:slate',
                    B: 'minecraft:bone'
            }
    )
})

//模组配方
ServerEvents.recipes(event => {
    
    //无尽手杖
    event.shapeless(
        Item.of('constructionwand:infinity_wand', '{wand_options:{cores:["constructionwand:core_angel","constructionwand:core_destruction"],cores_sel:0b,lock:"nolock"}}'),
        [
            'minecraft:wooden_axe'
        ]
    )
})

//原版配方
ServerEvents.recipes(event => {
    //鞍与马铠
    let tackRecipes = [
        ['minecraft:saddle', 'minecraft:leather', 'minecraft:leather'],
        ['minecraft:leather_horse_armor', 'minecraft:leather', 'minecraft:saddle'],
        ['minecraft:iron_horse_armor', 'minecraft:iron_ingot', 'minecraft:saddle'],
        ['minecraft:golden_horse_armor', 'minecraft:gold_ingot', 'minecraft:saddle'],
        ['minecraft:diamond_horse_armor', 'minecraft:diamond', 'minecraft:saddle']
    ]
    tackRecipes.forEach(row => {
        event.shaped(
            Item.of(row[0]),
            ['  M', 'SBM', 'M S'],
            { S: 'minecraft:string', M: row[1], B: row[2] }
        )
    })
    //荧光墨囊
    event.shapeless(
            Item.of('minecraft:glow_ink_sac'),
            [
                    'minecraft:ink_sac',
                    'minecraft:glowstone_dust'
            ]
    )
    //糖
    event.shapeless(
            Item.of('minecraft:sugar'),
            [
                    'minecraft:beetroot'
            ]
    )
    //甜菜根汤
    event.shapeless(
            Item.of('minecraft:beetroot_soup'),
            [
                    'minecraft:beetroot',
                    'minecraft:beetroot',
                    'minecraft:bowl'
            ]
    )
    //磁石
    event.shaped(
            Item.of('minecraft:lodestone', 2),
            [
                    ' A ',
                    ' B ',
                    ' A '
            ],
            {
                    A: 'minecraft:raw_iron',
                    B: 'minecraft:redstone'
            }
    )
    //灯笼
    event.shaped(
        Item.of('minecraft:lantern', 4),
        [
            ' A ',
            ' B ',
            ' C '
        ],
        {
            A: 'minecraft:iron_ingot',
            B: 'minecraft:chain',
            C: 'minecraft:coal',
        }
    )
    //灵魂灯笼
    event.shaped(
        Item.of('minecraft:soul_lantern', 4),
        [
            ' A ',
            ' B ',
            ' C '
        ],
        {
            C: 'minecraft:soul_sand',
            A: 'minecraft:iron_ingot',
            B: 'minecraft:chain',
        }
    )
    //铁链
    event.shaped(
        Item.of('minecraft:chain', 16),
        [
            '   ',
            ' A ',
            ' A '
        ],
        {
            A: 'minecraft:iron_ingot',
        }
    )
    //赭黄蛙明灯
    event.shapeless(
        Item.of('minecraft:ochre_froglight', 2),
        [
            'minecraft:horn_coral_block',
            'minecraft:ochre_froglight',
            'minecraft:horn_coral_block'
        ]
    )
    //青翠蛙明灯
    event.shapeless(
        Item.of('minecraft:verdant_froglight', 2),
        [
            'minecraft:tube_coral_block',
            'minecraft:verdant_froglight',
            'minecraft:tube_coral_block'
        ]
    )
    //珠光蛙明灯
    event.shapeless(
        Item.of('minecraft:pearlescent_froglight', 2),
        [
            'minecraft:brain_coral_block',
            'minecraft:pearlescent_froglight',
            'minecraft:brain_coral_block'
        ]
    )
    //物品展示框
    event.shaped(
        Item.of('minecraft:item_frame', 8),
        [
            'AAA',
            'ABA',
            'AAA'
        ],
        {
            A: 'hexcasting:slate',
            B: 'hexcasting:default_colorizer'
        }
    )
    //荧光物品展示框
    event.shaped(
        Item.of('minecraft:glow_item_frame', 8),
        [
            'ABA',
            'CDC',
            'EDE'
        ],
        {
            B: 'minecraft:glowstone_dust',
            C: 'minecraft:ink_sac',
            E: 'minecraft:leather',
            D: 'minecraft:paper',
            A: 'minecraft:stick'
        }
    )
    //深板岩
    event.shaped(
        Item.of('minecraft:deepslate', 8),
        [
            'AAA',
            'ABA',
            'AAA'
        ],
        {
            A: 'minecraft:stone',
            B: 'minecraft:coal'
        }
    )
    //切制铜块
    event.shapeless(Item.of('minecraft:cut_copper', 4), ['minecraft:copper_block'])
    ;[
        ['exposed_cut_copper', 'exposed_copper'],
        ['weathered_cut_copper', 'weathered_copper'],
        ['oxidized_cut_copper', 'oxidized_copper'],
        ['waxed_cut_copper', 'waxed_copper_block'],
        ['waxed_exposed_cut_copper', 'waxed_exposed_copper'],
        ['waxed_weathered_cut_copper', 'waxed_weathered_copper'],
        ['waxed_oxidized_cut_copper', 'waxed_oxidized_copper']
    ].forEach(([output, input]) => {
        event.shaped(Item.of(`minecraft:${output}`, 4), ['   ', ' A ', '   '], { A: `minecraft:${input}` })
    })
    //锁链头盔
    event.shaped(
        Item.of('minecraft:chainmail_helmet'),
        [
            'AAA',
            'A A',
            '   '
        ],
        {
            A: 'minecraft:copper_ingot'
        }
    )
    //锁链胸甲
    event.shaped(
        Item.of('minecraft:chainmail_chestplate'),
        [
            'A A',
            'AAA',
            'AAA'
        ],
        {
            A: 'minecraft:copper_ingot'
        }
    )
    //锁链护腿
    event.shaped(
        Item.of('minecraft:chainmail_leggings'),
        [
            'AAA',
            'A A',
            'A A'
        ],
        {
            A: 'minecraft:copper_ingot'
        }
    )
    //锁链靴子
    event.shaped(
        Item.of('minecraft:chainmail_boots'),
        [
            '   ',
            'A A',
            'A A'
        ],
        {
            A: 'minecraft:copper_ingot'
        }
    )
    //桶
    event.shaped(
        Item.of('minecraft:bucket'),
        [
            '   ',
            'A A',
            ' A '
        ],
        {
            A: 'minecraft:copper_ingot'
        }
    )
    //炼药锅
    event.shaped(
        Item.of('minecraft:cauldron'),
        [
            'A A',
            'A A',
            'AAA'
        ],
        {
            A: 'minecraft:copper_ingot'
        }
    )
    //漏斗
    event.shaped(
        Item.of('minecraft:hopper'),
        [
            'A A',
            'ABA',
            ' A '
        ],
        {
            B: '#minecraft:logs',
            A: 'minecraft:copper_ingot'
        }
    )
    // 秋水另加铜锭配方，保留原版燧石配方。
    event.shaped(
        Item.of('minecraft:flint_and_steel'),
        [
            ' A ',
            'B  ',
            '   '
        ],
        {
            B: 'minecraft:iron_ingot',
            A: 'minecraft:copper_ingot'
        }
    )
    //剪刀
    event.shaped(
        Item.of('minecraft:shears'),
        [
            ' A ',
            'A  ',
            '   '
        ],
        {
            A: 'minecraft:copper_ingot'
        }
    )
});

//模组配方
ServerEvents.recipes(event => {
    //紫水晶碎片
    event.shaped(
        Item.of('minecraft:amethyst_shard', 2),
        [
            '   ',
            ' A ',
            '   '
        ],
        {
            A: 'hexcasting:charged_amethyst'
        }
    )
    //紫水晶粉
    event.shaped(
        Item.of('hexcasting:amethyst_dust', 5),
        [
            '   ',
            ' A ',
            '   '
        ],
        {
            A: 'minecraft:amethyst_shard'
        }
    )
    //远古绘彩
    event.shaped(
        Item.of('hexcasting:ancient_colorizer'),
        [
            ' A ',
            'ABA',
            ' A '
        ],
        {
            B: 'minecraft:torchflower',
            A: 'hexcasting:amethyst_dust'
        }
    )
    //枢纽
    event.shaped(
        Item.of('hexal:mediafied_storage'),
        [
            ' A ',
            ' B ',
            ' A '
        ],
        {
            B: 'minecraft:ender_pearl',
            A: 'minecraft:shulker_shell'
        }
    )
    //促动石
    event.shaped(
        Item.of('hexcasting:impetus/rightclick'),
        [
            'ABA',
            'CDC',
            'AEA'
        ],
        {
            B: 'minecraft:quartz',
            E: 'hexcasting:charged_amethyst',
            D: 'minecraft:redstone',
            C: 'minecraft:paper',
            A: 'hexcasting:slate'
        }
    )
    //制动石
    event.shaped(
        Item.of('hexcasting:impetus/redstone'),
        [
            'ABA',
            'CDC',
            'AEA'
        ],
        {
            A: 'hexcasting:slate_block',
            C: 'hexcasting:charged_amethyst',
            B: 'minecraft:quartz',
            E: 'autumnfloodspedestal:pedestal',
            D: 'minecraft:dispenser'
        }
    )
    //红石导向石
    event.shaped(
        Item.of('hexcasting:directrix/redstone'),
        [
            'ABA',
            'CDC',
            'ABA'
        ],
        {
            B: 'hexcasting:slate_block',
            D: 'minecraft:repeater',
            C: 'minecraft:amethyst_shard',
            A: 'minecraft:deepslate_bricks'
        }
    )
    //布尔导向石
    event.shaped(
        Item.of('hexcasting:directrix/boolean'),
        [
            'ABA',
            'CDC',
            'ABA'
        ],
        {
            B: 'hexcasting:slate_block',
            D: 'minecraft:comparator',
            C: 'minecraft:amethyst_shard',
            A: 'minecraft:deepslate_bricks'
        }
    )
    //启迪木
    event.shaped(
            Item.of('hexcasting:edified_wood', 16),
            [
                    'AAA',
                    'ABA',
                    'AAA'
            ],
            {
                    A: 'hexcasting:edified_log',
                    B: 'hexcasting:default_colorizer'
            }
    )
    //阿卡夏桥接合成
    event.shaped(
            Item.of('hexcasting:akashic_connector', 64),
            [
                    'AAA',
                    'ABA',
                    'AAA'
            ],
            {
                    A: 'minecraft:amethyst_block',
                    B: 'hexcasting:slate_block'
            }
    )
    //阿卡夏书架合成
    event.shaped(
            Item.of('hexcasting:akashic_bookshelf', 64),
            [
                    'AAA',
                    'BBB',
                    'AAA'
            ],
            {
                    A: 'hexcasting:charged_amethyst',
                    B: 'minecraft:writable_book'
            }
    )
    //阿卡夏记录合成
    event.shaped(
            'hexcasting:akashic_record',
            [
                    '   ',
                    'ABA',
                    '   '
            ],
            {
                    A: 'hexcasting:charged_amethyst',
                    B: 'hexcasting:focus'
            }
    )
    //灵魂闪光绘彩
    event.shaped(
            Item.of('hexcasting:uuid_colorizer', 4),
            [
                    ' A ',
                    'BCD',
                    ' E '
            ],
            {
                    A: 'minecraft:sugar',
                    C: 'minecraft:ender_pearl',
                    D: 'minecraft:gunpowder',
                    E: 'hexcasting:amethyst_dust',
                    B: 'minecraft:redstone'
            }
    )
    //空无绘彩
    event.shaped(
            Item.of('hexcasting:default_colorizer', 4),
            [
                    ' A ',
                    'BCD',
                    ' E '
            ],
            {
                    B: 'minecraft:gunpowder',
                    E: 'minecraft:sugar',
                    A: 'hexcasting:amethyst_dust',
                    D: 'minecraft:redstone',
                    C: 'minecraft:charcoal'
            }
    )
    //缀品
    event.shaped(
        Item.of('hexcasting:trinket'),
        [
            ' AB',
            ' CA',
            'D  '
        ],
        {
            B: 'hexcasting:amethyst_dust',
            A: 'minecraft:amethyst_shard',
            D: 'minecraft:flint_and_steel',
            C: 'hexcasting:thought_knot'
        }
    )
    //造物
    event.shaped(
        Item.of('hexcasting:artifact'),
        [
            ' A ',
            'ABA',
            ' C '
        ],
        {
            B: 'hexcasting:charged_amethyst',
            A: 'minecraft:gold_ingot',
            C: 'minecraft:nautilus_shell'
        }
    )
    //核心
    event.shaped(
        Item.of('hexcasting:focus'),
        [
            'AB ',
            'BCB',
            ' BA'
        ],
        {
            C: 'minecraft:gold_ingot',
            A: 'minecraft:copper_ingot',
            B: 'minecraft:amethyst_shard'
        }
    )
    //淬灵晶瓦
    event.shaped(
            '8x hexcasting:quenched_allay_tiles', 
            [
                    'AAA',
                    'ABA',
                    'AAA'
            ], 
            {
                    A: 'hexcasting:slate_tiles',
                    B: 'hexcasting:quenched_allay_shard'
            }
    )
    //淬灵晶砖
    event.shaped(
            '8x hexcasting:quenched_allay_bricks', 
            [
                    'AAA',
                    'ABA',
                    'AAA'
            ], 
            {
                    A: 'hexcasting:slate_bricks',
                    B: 'hexcasting:quenched_allay_shard'
            }
    )
    //紫水晶瓦
    event.shaped(
        Item.of('hexcasting:amethyst_tiles', 8),
        [
            'AAA',
            'ABA',
            'AAA'
        ],
        {
            A: 'minecraft:amethyst_block',
            B: 'hexcasting:slate_tiles',
        }
    )
    //紫水晶砖
    event.shaped(
        Item.of('hexcasting:amethyst_bricks', 8),
        [
            'AAA',
            'ABA',
            'AAA'
        ],
        {
            A: 'minecraft:amethyst_block',
            B: 'hexcasting:slate_bricks',
        }
    )
    //板岩紫晶砖
    event.shaped(
        Item.of('hexcasting:slate_amethyst_bricks', 8),
        [
            'AAA',
            'ABA',
            'AAA'
        ],
        {
            B: 'minecraft:amethyst_block',
            A: 'hexcasting:slate_bricks'
        }
    )
    //板岩砖
    event.shaped(
        Item.of('hexcasting:slate_bricks', 4),
        [
            'AA ',
            'AA ',
            '   '
        ],
        {
            A: 'hexcasting:slate_block'
        }
    )
    //板岩瓦
    event.shaped(
        Item.of('hexcasting:slate_tiles', 4),
        [
            'AA ',
            'AA ',
            '   '
        ],
        {
            A: 'hexcasting:slate_bricks'
        }
    )
    //板岩柱
    event.shaped(
        Item.of('hexcasting:slate_pillar', 3),
        [
            ' A ',
            ' A ',
            ' A '
        ],
        {
            A: 'hexcasting:slate_block'
        }
    )
    //板岩小型砖
    event.shaped(
        Item.of('hexcasting:slate_bricks_small', 3),
        [
            '   ',
            'AAA',
            '   '
        ],
        {
            A: 'hexcasting:slate_block'
        }
    )
    //板岩紫晶瓦
    event.shaped(
        Item.of('hexcasting:slate_amethyst_tiles', 8),
        [
            'AAA',
            'ABA',
            'AAA'
        ],
        {
            B: 'minecraft:amethyst_block',
            A: 'hexcasting:slate_tiles'
        }
    )
    //板岩紫晶小型砖
    event.shaped(
        Item.of('hexcasting:slate_amethyst_bricks_small', 8),
        [
            'AAA',
            'ABA',
            'AAA'
        ],
        {
            B: 'minecraft:amethyst_block',
            A: 'hexcasting:slate_bricks_small'
        }
    )
    //板岩紫晶柱
    event.shaped(
        Item.of('hexcasting:slate_amethyst_pillar', 8),
        [
            'AAA',
            'ABA',
            'AAA'
        ],
        {
            B: 'minecraft:amethyst_block',
            A: 'hexcasting:slate_pillar'
        }
    )
    //山海经
    event.shaped(
        Item.of('patchouli:guide_book', '{"patchouli:book":"patchouli:autumn_floods"}'),
        [
            '   ',
            ' A ',
            '   '
        ],
        {
            A: 'minecraft:writable_book'
        }
    )
    //咒法学原版手册
    event.shapeless(
        Item.of('patchouli:guide_book', '{"patchouli:book":"hexcasting:thehexbook"}'),
        ['minecraft:book', 'hexcasting:amethyst_dust']
    )
    //透镜
    event.shaped(
        Item.of("hexcasting:lens").enchant('minecraft:protection', 10),
        [
            '   ',
            ' A ',
            '   '
        ],
        {
            A: 'minecraft:diamond'
        }
    )
    //淬灵法杖
    event.shaped(
        Item.of("hexcasting:staff/quenched").enchant('minecraft:looting', 10),
        [
            '   ',
            ' A ',
            '   '
        ],
        {
            A: 'hexcasting:quenched_allay_shard'
        }
    )
    //紫水晶灯
    event.shaped(
        Item.of('hexcasting:amethyst_sconce', 8),
        [
            ' A ',
            'BCB',
            'DED'
        ],
        {
            C: 'hexcasting:slate_amethyst_tiles',
            B: 'minecraft:amethyst_shard',
            A: 'hexcasting:default_colorizer',
            E: 'minecraft:copper_block',
            D: 'hexcasting:slate_amethyst_bricks'
        }
    )
    //纸卷轴
    event.shapeless(
        Item.of('hexcasting:scroll_paper', 8),
        [
            'hexcasting:scroll_small',
            '#minecraft:logs'
        ]
    )
});

//配方移除
ServerEvents.recipes(event => {
    for (var i of [
	//原版
	'minecraft:soul_lantern','minecraft:lantern','minecraft:chain','minecraft:glow_item_frame','minecraft:item_frame','minecraft:lodestone','minecraft:beetroot_soup','minecraft:fishing_rod',
    //建筑手杖
    'constructionwand:core_angel', 'constructionwand:iron_wand', 'constructionwand:stone_wand', 'constructionwand:core_destruction', 'constructionwand:diamond_wand','constructionwand:infinity_wand',
    //帕秋莉手册
    'patchouli:guide_book',
	//咒法学
	'hexcasting:akashic_connector','hexcasting:akashic_bookshelf','hexcasting:lens','hexcasting:jeweler_hammer','hexcasting:spellbook','hexcasting:amethyst_sconce','hexcasting:sub_sandwich','hexcasting:focus','hexcasting:cypher','hexcasting:trinket',"hexcasting:impetus/empty","hexcasting:directrix/empty",'hexcasting:scroll_paper',
    //咒法扩展
    'hexal:relay',
	//咒法装饰
	'hexcasting:amethyst_bricks', 'hexcasting:amethyst_dust_block', 'hexcasting:quenched_allay_bricks_small', 'hexcasting:quenched_allay_bricks', 'hexcasting:slate_tiles', 'hexcasting:quenched_allay_tiles', 'hexcasting:amethyst_tiles', 'hexcasting:scroll_paper_lantern', 'hexcasting:amethyst_pillar', 'hexcasting:amethyst_bricks_small', 'hexcasting:ancient_scroll_paper_lantern','hexcasting:ancient_scroll_paper',
	//启迪木材
	'hexcasting:edified_log_aventurine', 'hexcasting:edified_log_citrine', 'hexcasting:edified_log_purple','hexcasting:edified_log_amethyst','hexcasting:stripped_edified_wood','hexcasting:edified_fence_gate', 'hexcasting:edified_planks',  'hexcasting:edified_pressure_plate', 'hexcasting:edified_fence', 'hexcasting:edified_trapdoor', 'hexcasting:edified_slab', 'hexcasting:edified_button', 'hexcasting:edified_door', 'hexcasting:edified_stairs','hexcasting:edified_panel','hexcasting:edified_tile',
	//咒法法杖
	'hexcasting:staff/oak', 'hexcasting:staff/birch', 'hexcasting:staff/jungle', 'hexcasting:staff/acacia', 'hexcasting:staff/crimson', 'hexcasting:staff/warped', 'hexcasting:staff/cherry', 'hexcasting:staff/edified', 'hexcasting:staff/bamboo','hexcasting:staff/dark_oak','hexcasting:staff/spruce','hexcasting:staff/quenched','hexcasting:staff/mangrove','hexcasting:staff/mindsplice',
	//染色剂
	'hexcasting:pride_colorizer_demigirl','hexcasting:pride_colorizer_aroace','hexcasting:pride_colorizer_intersex','hexcasting:pride_colorizer_gay', 'hexcasting:pride_colorizer_pansexual', 'hexcasting:pride_colorizer_genderfluid', 'hexcasting:pride_colorizer_plural', 'hexcasting:pride_colorizer_nonbinary', 'hexcasting:pride_colorizer_lesbian', 'hexcasting:uuid_colorizer', 'hexcasting:default_colorizer', 'hexcasting:pride_colorizer_bisexual', 'hexcasting:pride_colorizer_genderqueer', 'hexcasting:pride_colorizer_agender', 'hexcasting:pride_colorizer_aromantic', 'hexcasting:pride_colorizer_transgender', 'hexcasting:pride_colorizer_asexual', 'hexcasting:pride_colorizer_demiboy','hexcasting:dye_colorizer_red', 'hexcasting:dye_colorizer_orange', 'hexcasting:dye_colorizer_yellow', 'hexcasting:dye_colorizer_green', 'hexcasting:dye_colorizer_cyan', 'hexcasting:dye_colorizer_blue', 'hexcasting:dye_colorizer_purple', 'hexcasting:dye_colorizer_black', 'hexcasting:dye_colorizer_white','hexcasting:dye_colorizer_magenta','hexcasting:dye_colorizer_light_blue','hexcasting:dye_colorizer_lime','hexcasting:dye_colorizer_pink','hexcasting:dye_colorizer_gray','hexcasting:dye_colorizer_light_gray','hexcasting:dye_colorizer_brown','hexcasting:ancient_colorizer'])
    event.remove({output : i})});

ServerEvents.recipes(event => {
    for (var i of [
	"minecraft:cut_copper","minecraft:exposed_cut_copper","minecraft:weathered_cut_copper","minecraft:oxidized_cut_copper","minecraft:waxed_cut_copper","minecraft:waxed_exposed_cut_copper","minecraft:waxed_weathered_cut_copper","minecraft:waxed_oxidized_cut_copper"
	])
    event.remove({id : i})});

//切石配方
ServerEvents.recipes(event => {
    let woodTypes = [
        'oak', 'spruce', 'birch', 'jungle', 
        'acacia', 'dark_oak', 'mangrove', 'cherry', 'bamboo'
    ]
    woodTypes.forEach(wood => {
        let logId = wood === 'bamboo' ? 'bamboo_block' : `${wood}_log`
        event.stonecutting(Item.of(`minecraft:${wood}_trapdoor`, 2), `minecraft:${logId}`)
        event.stonecutting(Item.of(`minecraft:${wood}_door`, 2), `minecraft:${logId}`)
        event.stonecutting(Item.of(`minecraft:${wood}_fence_gate`), `minecraft:${logId}`)
        event.stonecutting(Item.of(`minecraft:${wood}_fence`, 3), `minecraft:${logId}`)
        event.stonecutting(Item.of(`minecraft:${wood}_stairs`, 4), `minecraft:${logId}`)
        event.stonecutting(Item.of(`minecraft:${wood}_slab`, 8), `minecraft:${logId}`)
        event.stonecutting(Item.of(`minecraft:${wood}_sign`, 2), `minecraft:${logId}`)
    })
    event.stonecutting(
        Item.of('hexcasting:scroll_paper', 6),
        'minecraft:birch_log'
    )
    event.stonecutting(
        Item.of('minecraft:sand', 4),
        'minecraft:sandstone'
    )
    event.stonecutting(
        Item.of('minecraft:red_sand', 4),
        'minecraft:red_sandstone'
    )
    event.stonecutting(
        Item.of('minecraft:bone_meal', 6),
        'minecraft:bone'
    )
    event.stonecutting(
        Item.of('minecraft:blaze_powder', 4),
        'minecraft:blaze_rod'
    )
    event.stonecutting(
        Item.of('minecraft:iron_trapdoor', 2),
        'minecraft:iron_block'
    )
    event.stonecutting(
        Item.of('minecraft:heavy_weighted_pressure_plate', 5),
        'minecraft:iron_block'
    )
    event.stonecutting(
        Item.of('minecraft:iron_door', 5),
        'minecraft:iron_block'
    )
    event.stonecutting(
        Item.of('minecraft:iron_bars', 24),
        'minecraft:iron_block'
    )
    event.stonecutting(
        Item.of('minecraft:glowstone_dust', 4),
        'minecraft:glowstone'
    )
    event.stonecutting(
        Item.of('minecraft:nether_brick', 4),
        'minecraft:nether_bricks'
    )
    event.stonecutting(
        Item.of('minecraft:brick', 4),
        'minecraft:bricks'
    )
    event.stonecutting(
        Item.of('hexcasting:slate_tiles'),
        'hexcasting:slate_block'
    )
    event.stonecutting(
        Item.of('hexcasting:slate_bricks'),
        'hexcasting:slate_block'
    )
    event.stonecutting(
        Item.of('hexcasting:slate_bricks_small'),
        'hexcasting:slate_block'
    )
    event.stonecutting(
        Item.of('hexcasting:slate_pillar'),
        'hexcasting:slate_block'
    )
    event.stonecutting(
        Item.of('hexcasting:amethyst_tiles'),
        'minecraft:amethyst_block'
    )
    event.stonecutting(
        Item.of('hexcasting:amethyst_bricks'),
        'minecraft:amethyst_block'
    )
    event.stonecutting(
        Item.of('hexcasting:slate_amethyst_tiles'),
        'hexcasting:slate_amethyst_bricks'
    )
    event.stonecutting(
        Item.of('hexcasting:slate_amethyst_bricks_small'),
        'hexcasting:slate_amethyst_bricks'
    )
    event.stonecutting(
        Item.of('hexcasting:slate_amethyst_pillar'),
        'hexcasting:slate_amethyst_bricks'
    )
    event.stonecutting(
        Item.of('hexcasting:scroll_paper'),
        'hexcasting:ancient_scroll_paper'
    )
    event.stonecutting(
        Item.of('hexcasting:ancient_scroll_paper'),
        'hexcasting:scroll_paper'
    )
    event.stonecutting(
        Item.of('minecraft:string', 4),
        'minecraft:white_wool'
    )
    event.stonecutting(
        Item.of('minecraft:bone', 6),
        'minecraft:skeleton_skull'
    )
    event.stonecutting(
        Item.of('minecraft:coal', 6),
        'minecraft:wither_skeleton_skull'
    )
    event.stonecutting(
        Item.of('minecraft:amethyst_shard', 6),
        'minecraft:player_head'
    )
    event.stonecutting(
        Item.of('minecraft:gunpowder', 6),
        'minecraft:creeper_head'
    )
    event.stonecutting(
        Item.of('minecraft:gold_ingot', 6),
        'minecraft:piglin_head'
    )
    event.stonecutting(
        Item.of('minecraft:rotten_flesh', 6),
        'minecraft:zombie_head'
    )
    event.stonecutting(
        Item.of('hexcasting:slate', 2),
        'minecraft:deepslate'
    )
})


// 进世界解锁全部配方。直接写进配方书再整本下发，不弹“新配方”提示。
global.autumnUnlockRecipes = player => {
    let registries = player.server.registryAccess()
    let book = player.getRecipeBook()
    player.server.getRecipeManager().getRecipes().forEach(recipe => {
        if (!recipe.getResultItem(registries).isEmpty()) book.add(recipe)
    })
    book.sendInitialRecipeBook(player)
}

PlayerEvents.loggedIn(event => global.autumnUnlockRecipes(event.player))
