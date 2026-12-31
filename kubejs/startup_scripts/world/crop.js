//作物注册
StartupEvents.registry('block', event => {
    event.create("hexmedia","crop")
        .age(3)
        .displayName("水晶花")
        .texture("0", "kubejs:block/hexmedia_stage0")
        .texture("1", "kubejs:block/hexmedia_stage1")
        .texture("2", "kubejs:block/hexmedia_stage2")
        .texture("3", "kubejs:block/hexmedia_stage3")
        .bonemeal(() => 0) // 兜底：即使有漏网的催熟调用，也不推进生长阶段
        .survive((blockstate, level, pos) => {
            let soil = pos.below()
            return !level.hasChunkAt(soil) || level.getBlockState(soil).getBlock().getId() == "hexcasting:slate_block"
        })
        .growTick(() => 25)
        .item(seed =>{
            seed.texture("kubejs:item/hexmedia_seeds")
            .displayName("水晶花种子")
        })
        .dropSeed(false)
})


// 水晶花不能用骨粉催熟，发射器也不行。取消后骨粉不消耗
// 自然生长照常
ForgeEvents.onEvent('net.minecraftforge.event.entity.player.BonemealEvent', event => {
    if (event.getBlock().getBlock().getId() == 'kubejs:hexmedia') {
        event.setCanceled(true)
    }
})


// 右键收成熟作物并原地补种；手持任意物品、潜行都一样收。两端都取消右击，客户端才不会照常放置或使用手中物品。
let harvestAges = {
    'minecraft:wheat': 7, 'minecraft:carrots': 7, 'minecraft:potatoes': 7, 'minecraft:beetroots': 3,
    'minecraft:nether_wart': 3, 'minecraft:cocoa': 2, 'kubejs:hexmedia': 3
}
let $HarvestBlock = Java.loadClass('net.minecraft.world.level.block.Block')
let $HarvestResult = Java.loadClass('net.minecraft.world.InteractionResult')
let $HarvestGameEvent = Java.loadClass('net.minecraft.world.level.gameevent.GameEvent')

function harvestable(level, pos) {
    let state = level.getBlockState(pos)
    let ripe = harvestAges[state.block.id]
    if (ripe === undefined) return null
    let age = String(state).match(/age=(\d+)/)
    return age && Number(age[1]) === ripe ? state : null
}

ForgeEvents.onEvent('net.minecraftforge.event.entity.player.PlayerInteractEvent$RightClickBlock', event => {
    let player = event.getEntity()
    if (player.isSpectator()) return
    let level = event.getLevel()
    let pos = event.getPos()
    let state = harvestable(level, pos)
    if (state === null) {
        pos = pos.above()
        state = harvestable(level, pos)
    }
    if (state === null || !level.mayInteract(player, pos)) return
    if (!level.isClientSide()) {
        let block = state.block
        let drops = $HarvestBlock.getDrops(state, level, pos, level.getBlockEntity(pos), player, event.getItemStack().copy())
        let seed = false
        drops.forEach(stack => {
            // 掉落里和作物本身对应的第一组扣一个，当作补种用掉的种子
            if (!seed && stack.getItem() == block.asItem()) {
                stack.shrink(1)
                seed = true
            }
            $HarvestBlock.popResource(level, pos, stack)
        })
        state.spawnAfterBreak(level, pos, event.getItemStack(), true)
        let next = block.defaultBlockState()
        let facing = block.getStateDefinition().getProperty('facing')
        if (facing != null) next = next.setValue(facing, state.getValue(facing))
        level.levelEvent(2001, pos, $HarvestBlock.getId(next))
        level.setBlockAndUpdate(pos, next)
        player.gameEvent($HarvestGameEvent.BLOCK_CHANGE)
    }
    event.setCancellationResult($HarvestResult.sidedSuccess(level.isClientSide()))
    event.setCanceled(true)
})


// 普通难度下村民被僵尸杀死必定变僵尸村民（原版只有五成）。
// 在原版掷骰之前的转化事件里自己完成转化再取消事件。
let $VillagerEntity = Java.loadClass('net.minecraft.world.entity.npc.Villager')
let $VillagerEntityType = Java.loadClass('net.minecraft.world.entity.EntityType')
let $VillagerSpawnType = Java.loadClass('net.minecraft.world.entity.MobSpawnType')
let $VillagerGroupData = Java.loadClass('net.minecraft.world.entity.monster.Zombie$ZombieGroupData')
let $VillagerNbtOps = Java.loadClass('net.minecraft.nbt.NbtOps')
let $VillagerForgeFactory = Java.loadClass('net.minecraftforge.event.ForgeEventFactory')

ForgeEvents.onEvent('net.minecraftforge.event.entity.living.LivingConversionEvent$Pre', event => {
    let villager = event.getEntity()
    if (!(villager instanceof $VillagerEntity)) return
    if (event.getOutcome() != $VillagerEntityType.ZOMBIE_VILLAGER) return
    let level = villager.level
    if (level.isClientSide() || String(level.getDifficulty()).toUpperCase() !== 'NORMAL') return
    let zombie = villager.convertTo($VillagerEntityType.ZOMBIE_VILLAGER, false)
    if (zombie == null) return
    zombie.finalizeSpawn(level, level.getCurrentDifficultyAt(zombie.blockPosition()), $VillagerSpawnType.CONVERSION,
        new $VillagerGroupData(false, true), null)
    zombie.setVillagerData(villager.getVillagerData())
    zombie.setGossips(villager.getGossips().store($VillagerNbtOps.INSTANCE))
    zombie.setTradeOffers(villager.getOffers().createTag())
    zombie.setVillagerXp(villager.getVillagerXp())
    $VillagerForgeFactory.onLivingConvert(villager, zombie)
    level.levelEvent(null, 1026, villager.blockPosition(), 0)
    event.setCanceled(true)
})
