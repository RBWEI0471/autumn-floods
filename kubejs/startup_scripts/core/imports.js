// priority:10

// net.minecraft 相关
let Blocks = Java.loadClass('net.minecraft.world.level.block.Blocks')
let LivingEntity = Java.loadClass('net.minecraft.world.entity.LivingEntity')
let Mob = Java.loadClass('net.minecraft.world.entity.Mob')
let SpectralArrow = Java.loadClass('net.minecraft.world.entity.projectile.SpectralArrow')
let Villager = Java.loadClass('net.minecraft.world.entity.npc.Villager')
let WanderingTrader = Java.loadClass('net.minecraft.world.entity.npc.WanderingTrader')
let StringTag = Java.loadClass('net.minecraft.nbt.StringTag')
let ListTag = Java.loadClass('net.minecraft.nbt.ListTag')
let BlockPos = Java.loadClass('net.minecraft.core.BlockPos')
let Direction = Java.loadClass('net.minecraft.core.Direction')
let Container = Java.loadClass('net.minecraft.world.Container')
let ItemStack = Java.loadClass('net.minecraft.world.item.ItemStack')
let InteractionHand = Java.loadClass('net.minecraft.world.InteractionHand')
let WorldlyContainer = Java.loadClass('net.minecraft.world.WorldlyContainer')
let RecipeType = Java.loadClass('net.minecraft.world.item.crafting.RecipeType')
let IShapedRecipe = Java.loadClass('net.minecraftforge.common.crafting.IShapedRecipe')
let CraftingMenu = Java.loadClass('net.minecraft.world.inventory.CraftingMenu')
let ContainerLevelAccess = Java.loadClass('net.minecraft.world.inventory.ContainerLevelAccess')
let CompoundTag = Java.loadClass("net.minecraft.nbt.CompoundTag")
let DamageSource = Java.loadClass('net.minecraft.world.damagesource.DamageSource')
let Registries = Java.loadClass('net.minecraft.core.registries.Registries')
let ResourceKey = Java.loadClass('net.minecraft.resources.ResourceKey')
let ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
let AABB = Java.loadClass('net.minecraft.world.phys.AABB')
let TransientCraftingContainer = Java.loadClass('net.minecraft.world.inventory.TransientCraftingContainer')

// java 相关
let JavaUUID = Java.loadClass('java.util.UUID')

// at.petrak.hexcasting.common 相关
let HexRecipeStuffRegistry = Java.loadClass('at.petrak.hexcasting.common.recipe.HexRecipeStuffRegistry')
let ItemSpellbook = Java.loadClass('at.petrak.hexcasting.common.items.storage.ItemSpellbook')
let IXplatAbstractions = Java.loadClass('at.petrak.hexcasting.xplat.IXplatAbstractions')
let $OpGetEntitiesBy = Java.loadClass('at.petrak.hexcasting.common.casting.actions.selectors.OpGetEntitiesBy')
let HexEvalSounds = Java.loadClass('at.petrak.hexcasting.common.lib.hex.HexEvalSounds')
let FrozenPigment = Java.loadClass('at.petrak.hexcasting.api.pigment.FrozenPigment')

// at.petrak.hexcasting.api.casting 相关
let ParticleSpray = Java.loadClass('at.petrak.hexcasting.api.casting.ParticleSpray')
let RenderedSpell = Java.loadClass('at.petrak.hexcasting.api.casting.RenderedSpell')
let OperatorUtils = Java.loadClass('at.petrak.hexcasting.api.casting.OperatorUtils')
let ActionRegistryEntry = Java.loadClass('at.petrak.hexcasting.api.casting.ActionRegistryEntry')

// at.petrak.hexcasting.api.casting.castables 相关

// at.petrak.hexcasting.api.casting.eval 相关
let CastingEnvironmentComponent = Java.loadClass('at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent')

// at.petrak.hexcasting.api.casting.eval.vm 相关
let CastingImage = Java.loadClass('at.petrak.hexcasting.api.casting.eval.vm.CastingImage')
let CastingVM = Java.loadClass('at.petrak.hexcasting.api.casting.eval.vm.CastingVM')
let FrameEvaluate = Java.loadClass('at.petrak.hexcasting.api.casting.eval.vm.FrameEvaluate')
let FrameFinishEval = Java.loadClass('at.petrak.hexcasting.api.casting.eval.vm.FrameFinishEval')
let SpellContinuation = Java.loadClass('at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation')

// at.petrak.hexcasting.api.casting.eval.sideeffects 相关
let OperatorSideEffect = Java.loadClass('at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect')

// at.petrak.hexcasting.api.casting.eval.env 相关
let StaffCastEnv = Java.loadClass('at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv')
let PackagedItemCastEnv = Java.loadClass('at.petrak.hexcasting.api.casting.eval.env.PackagedItemCastEnv')

// io.yukkuric.hexop.ext.SilencedCastingEnv 相关
let SilencedCastingEnv = Java.loadClass('io.yukkuric.hexop.ext.SilencedCastingEnv')

// at.petrak.hexcasting.api.casting.iota 相关
let Iota = Java.loadClass('at.petrak.hexcasting.api.casting.iota.Iota')
let IotaType = Java.loadClass('at.petrak.hexcasting.api.casting.iota.IotaType')
let NullIota = Java.loadClass('at.petrak.hexcasting.api.casting.iota.NullIota')
let GarbageIota = Java.loadClass('at.petrak.hexcasting.api.casting.iota.GarbageIota')
let BooleanIota = Java.loadClass('at.petrak.hexcasting.api.casting.iota.BooleanIota')
let ContinuationIota = Java.loadClass('at.petrak.hexcasting.api.casting.iota.ContinuationIota')
let EntityIota = Java.loadClass('at.petrak.hexcasting.api.casting.iota.EntityIota')
let Vec3Iota = Java.loadClass('at.petrak.hexcasting.api.casting.iota.Vec3Iota')
let ListIota = Java.loadClass('at.petrak.hexcasting.api.casting.iota.ListIota')
let DoubleIota = Java.loadClass('at.petrak.hexcasting.api.casting.iota.DoubleIota')
let HexConfig = Java.loadClass('at.petrak.hexcasting.api.mod.HexConfig')
let PatternIota = Java.loadClass('at.petrak.hexcasting.api.casting.iota.PatternIota')

// at.petrak.hexcasting.api.casting.mishaps 相关
let Mishap = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.Mishap')
let MishapAlreadyBrainswept = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapAlreadyBrainswept')
let MishapBadBrainsweep = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapBadBrainsweep')
let MishapBadCaster = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster')
let MishapBadLocation = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapBadLocation')
let MishapBadOffhandItem = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapBadOffhandItem')
let MishapEntityTooFarAway = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapEntityTooFarAway')
let MishapInvalidIota = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota')
let MishapNotEnoughArgs = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs')
let MishapNotEnoughMedia = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughMedia')
let MishapOthersName = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapOthersName')

// ram.talia.hexal.xplat.IXplatAbstractions 相关
let HexalIXplatAbstractions = Java.loadClass('ram.talia.hexal.xplat.IXplatAbstractions')

// at.petrak.hexcasting.api.casting.math 相关
let HexDir = Java.loadClass('at.petrak.hexcasting.api.casting.math.HexDir')
let HexPattern = Java.loadClass('at.petrak.hexcasting.api.casting.math.HexPattern')
let EulerPathFinder = Java.loadClass('at.petrak.hexcasting.api.casting.math.EulerPathFinder')

// ram.talia.hexal.api.casting.mishaps 相关
let MishapNoBoundStorage = Java.loadClass('ram.talia.hexal.api.casting.mishaps.MishapNoBoundStorage')
let MishapStorageFull = Java.loadClass('ram.talia.hexal.api.casting.mishaps.MishapStorageFull')

// ram.talia.hexal.api.casting.iota 相关
let MoteIota = Java.loadClass('ram.talia.hexal.api.casting.iota.MoteIota')

let HexalConfig = Java.loadClass('ram.talia.hexal.api.config.HexalConfig')

// ram.talia.hexal.api.mediafieditems 相关
let ItemRecord = Java.loadClass('ram.talia.hexal.api.mediafieditems.ItemRecord')
let MediafiedItemManager = Java.loadClass('ram.talia.hexal.api.mediafieditems.MediafiedItemManager')

// ram.talia.moreiotas.api.casting.iota 相关
let StringIota = Java.loadClass('ram.talia.moreiotas.api.casting.iota.StringIota')

