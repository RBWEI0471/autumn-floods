JEIEvents.removeCategories(event => {
  // 不显示媒质瓶的制作分类
  event.remove('jei:information')
  event.remove('hexcasting:craft_phial')
  event.remove('hexcasting:edify_tree')
})

JEIEvents.hideItems(event => {
  event.hide('hexcasting:edified_slab')
  event.hide('hexcasting:lore_fragment')
})
