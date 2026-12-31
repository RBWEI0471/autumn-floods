//微操药水
MoreJSEvents.registerPotionBrewing(event => {
    event.removeByPotion(
        'minecraft:awkward',
        'hexcasting:amethyst_dust',
        "hexcasting:enlarge_grid")
    event.removeByPotion(
        'minecraft:awkward',
        'minecraft:rabbit_foot',
        "minecraft:leaping")
    event.addPotionBrewing(
        'minecraft:rabbit_foot',
        'minecraft:awkward',
        "minecraft:luck")
    event.addPotionBrewing(
        'minecraft:feather',
        'minecraft:awkward',
        "minecraft:leaping")})

// 鞘翅强化
ForgeEvents.onEvent('net.minecraftforge.event.AnvilUpdateEvent', event => {
    let elytra = event.getLeft()
    if (elytra.id !== 'minecraft:elytra' || event.getRight().id !== 'minecraft:dragon_head') return

    let result = elytra.withCount(1)
    result.orCreateTag.putBoolean('Unbreakable', true)
    event.setOutput(result)
    event.setMaterialCost(1)
    event.setCost(1)
})
