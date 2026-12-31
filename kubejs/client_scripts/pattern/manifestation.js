// 复用 Hex Casting 0.11.3 的普通哨卫绘制方法。
let $ManifestationSentinel = Java.loadClass('at.petrak.hexcasting.api.player.Sentinel')
let $ManifestationVec3 = Java.loadClass('net.minecraft.world.phys.Vec3')
let $ManifestationResourceKey = Java.loadClass('net.minecraft.resources.ResourceKey')
let $ManifestationRegistries = Java.loadClass('net.minecraft.core.registries.Registries')
let $ManifestationFloat = Java.loadClass('java.lang.Float')
let $ManifestationFailable = Java.loadClass('org.apache.commons.lang3.function.Failable')
let $ManifestationForge = Java.loadClass('net.minecraftforge.common.MinecraftForge')
let $ManifestationPriority = Java.loadClass('net.minecraftforge.eventbus.api.EventPriority')
let $ManifestationRenderEvent = Java.loadClass('net.minecraftforge.client.event.RenderLevelStageEvent')
let $ManifestationRenderStage = Java.loadClass('net.minecraftforge.client.event.RenderLevelStageEvent$Stage')

let manifestationRenderer = global.loadRawClass('at.petrak.hexcasting.client.render.HexAdditionalRenderers')
    .getDeclaredMethod('renderSentinel', [
        global.toRawClass($ManifestationSentinel),
        global.loadRawClass('net.minecraft.client.player.LocalPlayer'),
        global.loadRawClass('com.mojang.blaze3d.vertex.PoseStack'),
        $ManifestationFloat.TYPE
    ])
manifestationRenderer.setAccessible(true)

let manifestationClientLevel = null
let manifestationClientMarkers = new Map()

function setManifestationClientLevel(level) {
    if (level != null && level.equals(manifestationClientLevel)) return
    manifestationClientLevel = level
    manifestationClientMarkers.clear()
}

NetworkEvents.dataReceived('homo:manifestation', event => {
    let level = Client.level
    let data = event.data
    if (level == null || String(level.dimension) !== String(data.getString('dim'))) return
    setManifestationClientLevel(level)
    let id = data.getDouble('id')
    if (data.getBoolean('expired')) {
        manifestationClientMarkers.delete(id)
    } else {
        let pos = new $ManifestationVec3(data.getDouble('x'), data.getDouble('y'), data.getDouble('z'))
        let dimension = $ManifestationResourceKey.create($ManifestationRegistries.DIMENSION, level.dimension)
        manifestationClientMarkers.set(id, new $ManifestationSentinel(false, pos, dimension))
    }
})

ClientEvents.loggedOut(() => setManifestationClientLevel(null))

if (global.manifestationRenderListener)
    $ManifestationForge.EVENT_BUS.unregister(global.manifestationRenderListener)
let manifestationRenderListener = $ManifestationFailable.asConsumer(event => {
    if (manifestationClientMarkers.size === 0 || !event.getStage().equals($ManifestationRenderStage.AFTER_PARTICLES))
        return
    setManifestationClientLevel(Client.level)
    let player = Client.player
    if (player == null || manifestationClientMarkers.size === 0) return
    // Rhino 将 JS 数字装箱为 Double。原版绘制方法的参数类型是 float。
    let partialTick = new $ManifestationFloat(String(event.getPartialTick()))
    for (let sentinel of manifestationClientMarkers.values())
        manifestationRenderer.invoke(null, [sentinel, player, event.getPoseStack(), partialTick])
})
global.manifestationRenderListener = manifestationRenderListener
$ManifestationForge.EVENT_BUS.addListener(
    $ManifestationPriority.NORMAL, false, $ManifestationRenderEvent, manifestationRenderListener
)
