ClientEvents.tick((event) => {
  if (global.GKey.consumeClick() && !global.afCanvasIsOpen()) {
    event.player.sendData("global.GKey.consumeClick")
  }
})

ClientEvents.tick(event => {
  if (global.afCanvasIsOpen()) return
  let key = global.regKeyB;
  if (key.isDown()) {
    if (!event.player.getPersistentData().getBoolean("openBackpack")) {
      event.player.sendData("openBackpack")
      event.player.getPersistentData().putBoolean("openBackpack", true);
    }
  } else {
    if (event.player.getPersistentData().getBoolean("openBackpack")) {
      event.player.getPersistentData().putBoolean("openBackpack", false);
    }
  }
})

// 心灵感应持续报告按住的按键。
ClientEvents.tick(event => {
  if (global.afCanvasIsOpen()) return
  global.afSenseKeys.forEach((key, index) => {
    if (key.isDown()) event.player.sendData("afSenseKey", { index: index })
  })
})
