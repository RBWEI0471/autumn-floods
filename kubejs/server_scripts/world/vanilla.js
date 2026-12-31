// priority: -1
//农田踩踏
BlockEvents.farmlandTrampled(e => { e.cancel() })

//经验移除
EntityEvents.death(event => {
    if (event.entity.type == 'minecraft:giant' || event.entity.type == 'minecraft:allay') {
        event.entity.skipDropExperience()
    }
})

//究极苹果
ItemEvents.foodEaten(event => {
  let player = event.player
  let item = event.item
  if (item.id == 'minecraft:enchanted_golden_apple') {
      player.potionEffects.add('minecraft:resistance', 160, 4)
      player.potionEffects.add('minecraft:saturation', 160, 4)}})

//初始套件
PlayerEvents.loggedIn(event => {
    let player = event.player
    let hasStage = player.stages.has("oneInGame")
    if (!hasStage) {
        player.stages.add("oneInGame")
        player.give('8x hexcasting:sub_sandwich')
        player.give(Item.of("hexcasting:lens").enchant('minecraft:protection', 10))
        player.give(Item.of("hexcasting:staff/quenched").enchant('minecraft:looting', 10))
    }
})

