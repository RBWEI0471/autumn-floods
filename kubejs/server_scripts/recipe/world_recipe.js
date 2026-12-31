let $WorldRecipeHand = Java.loadClass('net.minecraft.world.InteractionHand')
let $WorldRecipeItem = Java.loadClass('net.minecraft.world.entity.item.ItemEntity')
let $WorldRecipeInventory = Java.loadClass('dev.latvian.mods.kubejs.item.PlayerMainInvWrapper')
let $WorldRecipeStacks = Java.loadClass('dev.latvian.mods.kubejs.item.ItemHandlerUtils')

function giveWorldRecipeResult(player, result) {
    let inventory = new $WorldRecipeInventory(player.getInventory())
    let remaining = $WorldRecipeStacks.insertItemStacked(inventory, result, false)
    if (!remaining.isEmpty()) {
        let level = player.level
        let drop = new $WorldRecipeItem(level, player.x, player.y, player.z, remaining)
        drop.setDefaultPickUpDelay()
        level.addFreshEntity(drop)
    }
}

// 法术书：中心淬灵方块，八角雕纹磨制黑石，十二条棱各一根朝向沿棱的板岩紫水晶柱，六个面心不要求方块
let worldBookFrame = [
    { id: 'minecraft:chiseled_polished_blackstone', offsets: [ [1, 1, 1], [1, 1, -1], [-1, 1, 1], [-1, 1, -1], [1, -1, 1], [1, -1, -1], [-1, -1, 1], [-1, -1, -1] ] },
    { id: 'hexcasting:slate_amethyst_pillar', axis: 'x', offsets: [ [0, 1, 1], [0, 1, -1], [0, -1, 1], [0, -1, -1] ] },
    { id: 'hexcasting:slate_amethyst_pillar', axis: 'z', offsets: [ [1, 1, 0], [-1, 1, 0], [1, -1, 0], [-1, -1, 0] ] },
    { id: 'hexcasting:slate_amethyst_pillar', axis: 'y', offsets: [ [1, 0, 1], [1, 0, -1], [-1, 0, 1], [-1, 0, -1] ] }
]

// 媒质瓶：原点在按钮下方三格的质道。y=-1、y=+1 的中心不要求方块
let worldBatteryCorners = [ [1, 1], [1, -1], [-1, 1], [-1, -1] ]
let worldBatteryEdges = [ [1, 0], [-1, 0], [0, 1], [0, -1] ]
let worldBatteryFrame = [
    { id: 'minecraft:polished_blackstone', offsets: worldBatteryEdges.concat(worldBatteryCorners).concat([ [0, 0] ]).map(o => [o[0], -2, o[1]]) },
    { id: 'hexcasting:scroll_paper', offsets: worldBatteryEdges.map(e => [e[0], -1, e[1]]).concat(worldBatteryEdges.map(e => [e[0], 1, e[1]])) },
    { id: 'hexcasting:slate_amethyst_tiles', offsets: worldBatteryCorners.map(c => [c[0], -1, c[1]]) },
    { id: 'hexal:slipway', offsets: [ [0, 0, 0] ] },
    { id: 'minecraft:glass', offsets: worldBatteryEdges.map(e => [e[0], 0, e[1]]) },
    { id: 'hexcasting:slate_amethyst_pillar', axis: 'y', offsets: worldBatteryCorners.map(c => [c[0], 0, c[1]]) },
    { id: 'hexcasting:slate_pillar', axis: 'y', offsets: worldBatteryCorners.map(c => [c[0], 1, c[1]]) },
    { id: 'minecraft:chiseled_polished_blackstone', offsets: [ [0, 2, 0] ] },
    { id: 'minecraft:polished_blackstone_slab', slab: 'bottom', offsets: worldBatteryEdges.concat(worldBatteryCorners).map(o => [o[0], 2, o[1]]) }
]

function worldRecipeMatches(origin, groups) {
    return groups.every(group => group.offsets.every(offset => {
        let block = origin.offset(offset[0], offset[1], offset[2])
        return block.id === group.id && (!group.slab || block.properties.type === group.slab) &&
            (!group.axis || block.properties.axis === group.axis)
    }))
}

function clearWorldRecipeStructure(block, bottom, top) {
    let level = block.getLevel()
    let pos = block.pos
    let occupied = []
    let air = $Blocks.AIR.defaultBlockState()
    for (let y = bottom; y <= top; y++) {
        for (let x = -1; x <= 1; x++) {
            for (let z = -1; z <= 1; z++) {
                let cell = pos.offset(x, y, z)
                let state = level.getBlockState(cell)
                if (state.equals(air)) continue
                if (AutumnFloods.guard.blocksChange(level, cell, state, air)) return false
                occupied.push(cell)
            }
        }
    }
    // fill 也清理匹配布局以外的格子；只有整个区域已清空才结算。
    let area = [pos.x - 1, pos.y + bottom, pos.z - 1, pos.x + 1, pos.y + top, pos.z + 1].join(' ')
    let changed = level.server.runCommandSilent(`execute in ${level.dimension} run fill ${area} minecraft:air`)
    if (changed === occupied.length) return changed > 0
    // 拆去支撑时，按钮等附着方块会自行脱落，fill 不把它们算作直接改动。
    return changed > 0 && occupied.every(cell => level.getBlockState(cell).isAir())
}

//阿卡夏树：对樱花树苗使用紫水晶粉，立即长成启迪树，1% 长成阿卡夏树
let worldEdifiedTrees = ['amethyst', 'aventurine', 'citrine']
let $WorldRecipeNbt = Java.loadClass('net.minecraft.nbt.CompoundTag')
let $WorldRecipeNbtUtils = Java.loadClass('net.minecraft.nbt.NbtUtils')
let $WorldRecipeRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')

// 结构里树干在 (5, 0, 5)，对齐到树苗处；只填空气和可替换的植物，不覆盖已有方块。
function placeAkashicTree(level, root) {
    // 记录在树苗上方 2 格；上方 5 格不空就当长不出，免得扣了粉拿不到记录。
    let air = $Blocks.AIR.defaultBlockState()
    for (let dy = 1; dy <= 5; dy++) {
        let pos = root.offset(0, dy, 0)
        let old = level.getBlockState(pos)
        if (!old.isAir() && !(old.canBeReplaced() && old.getFluidState().isEmpty())) return false
        if (AutumnFloods.guard.blocksChange(level, pos, old, air)) return false
    }
    let template = level.getStructureManager().get(Utils.id('lootjs:empty_test_structure')).orElse(null)
    if (template === null) return false
    let data = template.save(new $WorldRecipeNbt())
    let palette = data.getList('palette', 10)
    let states = []
    let lookup = $WorldRecipeRegistries.BLOCK.asLookup()
    for (let i = 0; i < palette.size(); i++) states.push($WorldRecipeNbtUtils.readBlockState(lookup, palette.getCompound(i)))
    let blocks = data.getList('blocks', 10)
    for (let i = 0; i < blocks.size(); i++) {
        let entry = blocks.getCompound(i)
        let state = states[entry.getInt('state')]
        if (state.isAir()) continue
        let offset = entry.getList('pos', 3)
        let pos = root.offset(offset.getInt(0) - 5, offset.getInt(1), offset.getInt(2) - 5)
        let old = level.getBlockState(pos)
        if (!pos.equals(root) && !old.isAir() && !(old.canBeReplaced() && old.getFluidState().isEmpty())) continue
        if (AutumnFloods.guard.blocksChange(level, pos, old, state)) continue
        // 18：同步客户端但不做形状更新，避免结构里的附着方块在放置途中脱落。
        if (!level.setBlock(pos, state, 18)) continue
        if (entry.contains('nbt')) {
            let entity = level.getBlockEntity(pos)
            if (entity !== null) {
                entity.load(entry.getCompound('nbt'))
                entity.setChanged()
                level.sendBlockUpdated(pos, state, state, 2)
            }
        }
    }
    return true
}

// 照原版树苗的做法：先移走树苗再放树，长不出就放回。
function placeEdifiedTree(level, root, sapling) {
    let tree = worldEdifiedTrees[Math.floor(Math.random() * worldEdifiedTrees.length)]
    level.setBlock(root, $Blocks.AIR.defaultBlockState(), 4)
    let grown = level.server.runCommandSilent(`execute in ${level.dimension} run place feature hexcasting:${tree}_edified_tree ${root.x} ${root.y} ${root.z}`) > 0
    if (!grown) level.setBlock(root, sapling, 4)
    return grown
}

BlockEvents.rightClicked('minecraft:cherry_sapling', event => {
    let { player, block, level, item } = event
    if (item.id !== 'hexcasting:amethyst_dust') return
    let root = block.pos
    let sapling = level.getBlockState(root)
    if (AutumnFloods.guard.blocksChange(level, root, sapling, $Blocks.AIR.defaultBlockState())) return
    if (Math.random() < 0.01 ? placeAkashicTree(level, root) : placeEdifiedTree(level, root, sapling)) {
        if (!player.isCreative()) item.shrink(1)
        event.success()
    }
})

// 法术书合成：手持核心右击中心的阿卡夏记录
BlockEvents.rightClicked('hexcasting:akashic_record', event => {
    let { item, block, player } = event
    if (item.id !== 'hexcasting:focus') return
    if (!worldRecipeMatches(block, worldBookFrame)) return
    if (!clearWorldRecipeStructure(block, -1, 1)) {
        event.cancel()
        return
    }
    item.shrink(1)
    giveWorldRecipeResult(player, Item.of('hexcasting:spellbook'))
    event.success()
})

// 质道：生成的同时掉落一颗水晶花种子
BlockEvents.rightClicked('hexcasting:conjured_light', event => {
    let { item, block, level, hand } = event
    if (hand !== $WorldRecipeHand.MAIN_HAND || item.id !== 'hexcasting:quenched_allay_shard') return
    if (!level.setBlock(block.pos, Block.getBlock('hexal:slipway').defaultBlockState(), 3)) return
    item.shrink(1)
    block.popItem(Item.of('kubejs:hexmedia_seed'))
    event.success()
})

// 媒质瓶
BlockEvents.rightClicked(event => {
    let { block, player } = event
    if (block.id !== 'minecraft:polished_blackstone_button') return
    let origin = block.offset(0, -3, 0)
    if (!worldRecipeMatches(origin, worldBatteryFrame)) return
    // 一个世界只生效一次，记在随存档保存的服务端数据里
    let worldData = block.level.server.persistentData
    if (worldData.getBoolean('autumnfloods_infinite_flask_made')) return
    if (clearWorldRecipeStructure(block, -5, 0)) {
        worldData.putBoolean('autumnfloods_infinite_flask_made', true)
        giveWorldRecipeResult(player, Item.of('hexcasting:battery', '{"hexcasting:media":0L,"hexcasting:start_media":9223372036854775807L,autumnfloods_infinite_flask:1b}'))
        event.success()
    }
})
