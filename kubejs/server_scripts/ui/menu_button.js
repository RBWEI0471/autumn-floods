// priority: 10

let BackpackStack = Java.loadClass('net.minecraft.world.item.ItemStack')
let BackpackListTag = Java.loadClass('net.minecraft.nbt.ListTag')

global.autumnOpenBackpack = (player, dataKey) => {
    player.openMenu(new $SimpleMenuProvider((id, inventory) => {
        let data = player.persistentData
        let saved = data.getList(dataKey, 10)
        let chest = $ChestMenu.sixRows(id, inventory)
        let backpack = chest.getContainer()
        for (let slot = 0; slot < Math.min(saved.size(), 54); slot++) {
            let tag = saved.getCompound(slot)
            if (tag.isEmpty()) continue
            backpack.setItem(slot, BackpackStack.of(tag))
        }
        if (!data.contains(dataKey)) data.put(dataKey, saved)

        // 菜单每次改动物品时就更新玩家数据，重开和断线存盘都能读到。
        backpack.addListener(container => {
            let items = new BackpackListTag()
            for (let slot = 0; slot < container.getContainerSize(); slot++) {
                let item = container.getItem(slot)
                let tag = new CompoundTag()
                if (!item.isEmpty()) item.save(tag)
                items.add(tag)
            }
            data.put(dataKey, items)
        })
        return chest
    }, Component.translatable('背包')))
}

NetworkEvents.dataReceived('openBackpack', event => {
    global.autumnOpenBackpack(event.player, 'bigChestItems')
})

function registerBackpackUtility(channel, menuClass, title) {
    NetworkEvents.dataReceived(channel, event => {
        let { player, level } = event
        // 虚拟工作台使用玩家当下的位置作为菜单的访问位置。
        let access = func => {
            func.apply(level, player.blockPosition())
            return $Optional.empty()
        }
        player.openMenu(new $SimpleMenuProvider((id, inventory) => new menuClass(id, inventory, access),
            Component.translatable(title)))
    })
}

registerBackpackUtility('crafting_table', $CraftingMenu, '工作台')

NetworkEvents.dataReceived('enderchest', event => {
    let player = event.player
    player.openInventoryGUI(player.enderChestInventory, Component.translatable('container.enderchest'))
})

// 垃圾桶关闭时丢弃内容。
NetworkEvents.dataReceived('trashcan', event => {
    event.player.openMenu(new $SimpleMenuProvider((id, inventory) => $ChestMenu.sixRows(id, inventory),
        Component.translatable('垃圾桶')))
})

registerBackpackUtility('stonecutter', $StonecutterMenu, '切石机')
registerBackpackUtility('anvil', $AnvilMenu, '铁砧')


// 整理按钮。背包界面整理玩家主背包（不动快捷栏、护甲、副手）；箱子和潜影盒另有整理容器的按钮。
let $SortShulkerMenu = Java.loadClass('net.minecraft.world.inventory.ShulkerBoxMenu')
let $SortItem = Java.loadClass('net.minecraft.world.item.Item')
let $SortEnchantments = Java.loadClass('net.minecraft.world.item.enchantment.EnchantmentHelper')

// 类别顺序照夸克：食物、火把、镐锹斧剑、其他工具、护甲、弓弩三叉戟、箭、药水、矿车、铁轨、染料、其他物品、方块
let sortClasses = ['PickaxeItem', 'ShovelItem', 'AxeItem', 'SwordItem', 'DiggerItem', 'ArmorItem', 'BowItem',
    'CrossbowItem', 'TridentItem', 'ArrowItem', 'PotionItem', 'MinecartItem'].map(name =>
    Java.loadClass('net.minecraft.world.item.' + name))
let sortTorches = ['minecraft:torch', 'minecraft:soul_torch', 'minecraft:redstone_torch']
let sortRails = ['minecraft:rail', 'minecraft:powered_rail', 'minecraft:detector_rail', 'minecraft:activator_rail']
let $SortDyeItem = Java.loadClass('net.minecraft.world.item.DyeItem')
let $SortBlockItem = Java.loadClass('net.minecraft.world.item.BlockItem')

function sortKey(stack) {
    let item = stack.getItem()
    let id = String(stack.id)
    let enchants = 0
    $SortEnchantments.getEnchantments(stack).values().forEach(level => { enchants += Number(level) })
    let key
    if (stack.isEdible()) {
        let food = item.getFoodProperties()
        key = [0, -food.getNutrition(), -food.getSaturationModifier()]
    } else if (sortTorches.indexOf(id) >= 0) {
        key = [1, sortTorches.indexOf(id)]
    } else {
        let type = sortClasses.findIndex(cls => item instanceof cls)
        if (type >= 0) {
            key = [2 + type]
            if (type <= 2 || type === 4) key.push(-item.getTier().getSpeed())
            if (type === 3) key.push(-item.getTier().getAttackDamageBonus())
            if (type === 5) key.push(-item.getEquipmentSlot().ordinal())
            if (type <= 8) key.push(-enchants, stack.getDamageValue())
        } else if (sortRails.indexOf(id) >= 0) {
            key = [14, sortRails.indexOf(id)]
        } else if (item instanceof $SortDyeItem) {
            key = [15]
        } else {
            key = [item instanceof $SortBlockItem ? 17 : 16]
        }
    }
    return key.concat([$SortItem.getId(item), stack.getDamageValue(), -stack.getCount(), String(stack.nbt)])
}

function compareSortKey(a, b) {
    for (let i = 0; i < Math.min(a.length, b.length); i++) {
        if (a[i] < b[i]) return -1
        if (a[i] > b[i]) return 1
    }
    return a.length - b.length
}

// 合并按物品自己的堆叠上限（biggerstacks 下可到 1024），超出的另起一组
function sortContainer(container, from, to) {
    let merged = []
    for (let slot = from; slot < to; slot++) {
        let stack = container.getItem(slot).copy()
        for (let i = 0; i < merged.length && !stack.isEmpty(); i++) {
            let target = merged[i]
            if (!BackpackStack.isSameItemSameTags(target, stack)) continue
            let moved = Math.min(stack.getCount(), target.getMaxStackSize() - target.getCount())
            if (moved <= 0) continue
            target.grow(moved)
            stack.shrink(moved)
        }
        if (!stack.isEmpty()) merged.push(stack)
    }
    let sorted = merged.map(stack => ({ stack: stack, key: sortKey(stack) }))
    sorted.sort((a, b) => compareSortKey(a.key, b.key))
    for (let slot = from; slot < to; slot++) {
        let entry = sorted[slot - from]
        container.setItem(slot, entry ? entry.stack : Item.empty)
    }
    container.setChanged()
}

global.autumnSort = (player, playerSide) => {
    if (player.isSpectator()) return
    if (playerSide) {
        sortContainer(player.getInventory(), 9, 36)
        return
    }
    // f_36096_ = Player.containerMenu，f_40218_ = Slot.container
    let menu = global.getField(player, 'f_36096_')
    if (!(menu instanceof $ChestMenu) && !(menu instanceof $SortShulkerMenu)) return
    let container = global.getField(menu.getSlot(0), 'f_40218_')
    sortContainer(container, 0, container.getContainerSize())
}

NetworkEvents.dataReceived('afSort', event => {
    global.autumnSort(event.player, event.data.getBoolean('player'))
})
