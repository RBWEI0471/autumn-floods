if (Platform.isClientEnvironment()) {
    let $Button = Java.loadClass("net.minecraft.client.gui.components.Button")
    let $InventoryScreen = Java.loadClass("net.minecraft.client.gui.screens.inventory.InventoryScreen")
    let $KeyMapping = Java.loadClass("net.minecraft.client.KeyMapping");
    let $GLFWkey = Java.loadClass("org.lwjgl.glfw.GLFW");
    let $KeyMappingRegistry = Java.loadClass("dev.architectury.registry.client.keymappings.KeyMappingRegistry")

    global.regKeyB = new $KeyMapping(
      "B键",
      $GLFWkey.GLFW_KEY_B,
      "背包"
    )

    // 遥感之纯化的十个按键，下标即图案参数，默认不绑定
    global.afSenseKeys = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9].map(i =>
      new $KeyMapping("遥感按键 " + i, $GLFWkey.GLFW_KEY_UNKNOWN, "心灵感应"))

    global.GKey = new $KeyMapping(
      "G键",
      $GLFWkey.GLFW_KEY_G,
      "施法"
    )
 
    ClientEvents.init(() => {
      global.afSenseKeys.forEach(key => $KeyMappingRegistry.register(key))
      $KeyMappingRegistry.register(global.GKey)
      $KeyMappingRegistry.register(global.regKeyB)
    })

    let $ContainerScreen = Java.loadClass("net.minecraft.client.gui.screens.inventory.ContainerScreen")
    let $ShulkerBoxScreen = Java.loadClass("net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen")
    let $Tooltip = Java.loadClass("net.minecraft.client.gui.components.Tooltip")

    // 整理按钮 10×12：玩家侧在主背包右上角，与 quickstack 的按钮并排、上沿对齐；容器侧在界面右上角
    ForgeEvents.onEvent("net.minecraftforge.client.event.ScreenEvent$Init$Post", (event) => {
        let screen = event.screen
        let container = screen instanceof $ContainerScreen || screen instanceof $ShulkerBoxScreen
        if (!container && !(screen instanceof $InventoryScreen)) return
        let add = (x, y, player, tip) => screen.addRenderableWidget($Button.builder(Text.of('^'), () =>
            Client.player.sendData('afSort', { player: player }))
            .bounds(screen.guiLeft + x, screen.guiTop + y, 10, 12)
            .tooltip($Tooltip.create(Text.of(tip))).build())
        add(158, screen.getYSize() - 97, true, '整理物品栏')
        if (container) add(screen.getXSize() - 18, 5, false, '整理容器')
    })

    ForgeEvents.onEvent("net.minecraftforge.client.event.ScreenEvent$Init$Post", (event) => {
        let screen = event.screen
        if (!(screen instanceof $InventoryScreen)) return
        let right = screen.guiLeft + screen.getXSize()
        let top = screen.guiTop
        let buttons = [
            ['i', 'crafting_table', -79, 61, 18],
            ['h', 'enderchest', -61, 61, 18],
            ['x', 'trashcan', 0, 142, 20],
            ['p', 'anvil', -100, 35, 18],
            ['q', 'stonecutter', -100, 17, 18]
        ]
        buttons.forEach(([glyph, channel, x, y, size]) => {
            screen.addRenderableWidget($Button.builder(Text.of(glyph).font('kubejs:texture_font'), () =>
                Client.player.sendData(channel, {}))
                .bounds(right + x, top + y, size, size).build())
        })
    })

}
