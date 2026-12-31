package com.yhy.autumnfloods.click;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import com.yhy.autumnfloods.mixin.click.MerchantMenuClickAccess;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;

import java.util.List;
import java.util.Set;
import net.minecraft.world.entity.RelativeMovement;

/**
 * 替玩家对远处（可在别的维度）目标点一次左键或右键。目标为实体时 pos、side 传 null；否则 entity 传 null，side 为零向量时取顶面。
 */
public final class ClickService {
    public static final ClickService INSTANCE = new ClickService();
    private static final double EYE_DISTANCE = 0.5;

    // 这次点击从哪里看。玩家不挪位置，靠视线找目标的物品用这个起点；目标是实体时 eye 为 null。
    private record Aim(Player player, Vec3 at, Vec3 eye, Direction face) {}
    private Aim aim;

    // 正在别的维度点击的玩家：点击期间“所在世界”换成 there，结束时回到 home。
    private record Away(ServerPlayer player, ServerLevel home, ServerLevel there) {}
    private Away away;

    private ClickService() {}

    // 只在玩家实际身处目标世界时为真。
    boolean isAway(Entity entity) {
        return away != null && away.player == entity && away.player.serverLevel() == away.there;
    }

    // 点击途中死亡时要先回到原世界，掉落物才不会落到别的维度。
    void returnHome(Entity entity) {
        if (isAway(entity)) away.player.setServerLevel(away.home);
    }

    // 原版在操作被拒时直接给点击者回发方块内容，客户端会把别的维度的方块画进当前维度。
    // 同维传送的待确认位置记在监听器上，换回原监听器后对不上，所以点击期间不传送点击者。
    private static final class AwayListener extends ServerGamePacketListenerImpl {
        AwayListener(ServerGamePacketListenerImpl real, ServerPlayer player) {
            super(player.server, real.connection, player);
            // 构造器会接管连接，收包仍交回原监听器。
            real.connection.setListener(real);
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener) {
            if (packet instanceof ClientboundBlockUpdatePacket || packet instanceof ClientboundBlockEntityDataPacket) return;
            super.send(packet, listener);
        }

        @Override
        public void teleport(double x, double y, double z, float yaw, float pitch, Set<RelativeMovement> relative) {}
    }

    /** player 是否正在由法术点击。 */
    public boolean clicking(Player player) {
        return aim != null && aim.player == player;
    }

    /** 点击期间返回指定的视线结果；其他时候返回 null，走原版。 */
    public BlockHitResult sight(Level level, Player player, ClipContext.Fluid fluid) {
        var current = aim;
        if (current == null || current.player != player) return null;
        if (current.eye == null)
            return BlockHitResult.miss(current.at, current.face, BlockPos.containing(current.at));
        var look = Vec3.atLowerCornerOf(current.face.getNormal()).reverse();
        var end = current.eye.add(look.scale(player.getBlockReach()));
        return level.clip(new ClipContext(current.eye, end, ClipContext.Block.OUTLINE, fluid, player));
    }

    /** 点击期间手上是临时物品，带点击者背包的界面不做整包同步。 */
    public boolean hidesSync(AbstractContainerMenu menu) {
        var current = aim;
        if (current == null) return false;
        var inventory = current.player.getInventory();
        return menu.slots.stream().anyMatch(slot -> slot.container == inventory);
    }

    // 非空时该玩家的距离判断一律通过，只在检查远程界面的 stillValid 期间设置。
    private Player unrestricted;

    public boolean ignoresDistance(Object entity) {
        return unrestricted == entity;
    }

    /** 点击打开的界面只放行距离，原版检查的其他条件照旧；交易对象被移除时另按失效处理。 */
    public boolean stillValid(AbstractContainerMenu menu, Player player, BooleanSupplier original) {
        if (!((ClickMenu) menu).autumnfloods$remote()) return original.getAsBoolean();
        // 原版靠距离保证交易对象在场；放开距离后，卸载的实体仍能交易且次数不存盘。
        if (menu instanceof MerchantMenu && ((MerchantMenuClickAccess) menu).af$trader() instanceof Entity trader
                && trader.isRemoved()) return false;
        var previous = unrestricted;
        unrestricted = player;
        try {
            return original.getAsBoolean();
        } finally {
            unrestricted = previous;
        }
    }

    // 还原后整包同步一次：补上被拦下的内容和点击中直接发出的单槽包。
    private static void resync(ServerPlayer player) {
        player.inventoryMenu.sendAllDataToRemote();
        if (player.containerMenu != player.inventoryMenu) player.containerMenu.sendAllDataToRemote();
    }

    /** 在玩家所在世界，用指定槽位的物品点击。 */
    public void useSlot(ServerPlayer player, int slot, boolean attack, Entity entity, Vec3 pos, Vec3 side) {
        useSlot(player, player.serverLevel(), slot, attack, entity, pos, side);
    }

    /**
     * 用指定槽位的物品点击 level 里的目标（目标为实体时取实体所在世界），
     * 手上剩下的物品放回该槽位，其他产物进背包或掉落。
     */
    public void useSlot(ServerPlayer player, ServerLevel level, int slot, boolean attack, Entity entity, Vec3 pos, Vec3 side) {
        var inventory = player.getInventory();
        var worn = player.getMainHandItem();
        press(player, level, inventory.removeItemNoUpdate(slot), worn, attack, entity, pos, side, rest -> {
            if (rest.isEmpty()) return;
            // 点击中进背包的产物可能占了刚空出的原槽位，挪开让手上物品放回原处。
            var added = inventory.getItem(slot);
            inventory.setItem(slot, rest);
            if (!added.isEmpty()) inventory.placeItemBackInInventory(added);
        });
        resync(player);
    }

    /** 在玩家所在世界，用背包外的一份物品点击，返回点击后手上剩下的物品。 */
    public ItemStack useItem(ServerPlayer player, ItemStack item, boolean attack, Entity entity, Vec3 pos, Vec3 side) {
        return useItem(player, player.serverLevel(), item, attack, entity, pos, side);
    }

    /** 同上，目标在 level 里（目标为实体时取实体所在世界）。 */
    public ItemStack useItem(ServerPlayer player, ServerLevel level, ItemStack item, boolean attack, Entity entity, Vec3 pos, Vec3 side) {
        var rest = new ItemStack[] {ItemStack.EMPTY};
        press(player, level, item, player.getMainHandItem(), attack, entity, pos, side, left -> rest[0] = left);
        resync(player);
        return rest[0];
    }

    // worn 是属性修饰符当前对应的主手物品：同一刻内换手不会自动换修饰符。
    // giveBack 接收点击后手上剩下的物品，点击中途抛异常也会调用。
    private void press(ServerPlayer player, ServerLevel level, ItemStack item, ItemStack worn, boolean attack,
                       Entity entity, Vec3 pos, Vec3 side, Consumer<ItemStack> giveBack) {
        if (entity == player) {
            giveBack.accept(item);
            return;
        }
        if (entity != null) level = (ServerLevel) entity.level();
        Direction face;
        Vec3 eye = null;
        float yaw = player.getYRot(), pitch;
        if (entity == null) {
            face = side.lengthSqr() == 0 ? Direction.UP : Direction.getNearest(side.x, side.y, side.z);
            var block = BlockPos.containing(pos);
            var axis = face.getAxis();
            double plane = block.get(axis) + (face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
            eye = pos.with(axis, plane).add(Vec3.atLowerCornerOf(face.getNormal()).scale(EYE_DISTANCE));
            if (axis.isVertical()) pitch = face == Direction.UP ? 90 : -90;
            else {
                yaw = face.getOpposite().toYRot();
                pitch = 0;
            }
        } else {
            var box = entity.getBoundingBox();
            var center = box.getCenter();
            var look = center.subtract(player.getEyePosition()).normalize();
            var outside = center.subtract(look.scale(box.getXsize() + box.getYsize() + box.getZsize()));
            pos = box.clip(outside, center).orElse(center);
            face = Direction.getNearest(-look.x, -look.y, -look.z);
            yaw = yawOf(look);
            pitch = pitchOf(look);
        }

        var inventory = player.getInventory();
        int selected = inventory.selected;
        var original = inventory.getItem(selected);
        var wornModifiers = worn.getAttributeModifiers(EquipmentSlot.MAINHAND);
        var itemModifiers = item.getAttributeModifiers(EquipmentSlot.MAINHAND);
        float fromYaw = player.getYRot(), fromPitch = player.getXRot(), fromHead = player.getYHeadRot();
        boolean wasUsing = player.isUsingItem();
        var previousAim = aim;
        var previousAway = away;
        var home = player.serverLevel();
        var connection = player.connection;
        boolean crossing = level != home;
        var menuBefore = player.containerMenu;
        var menus = player.containerMenu == player.inventoryMenu
                ? List.<AbstractContainerMenu>of(player.inventoryMenu)
                : List.of(player.inventoryMenu, player.containerMenu);

        // 点击期间客户端不应看到临时换手：停掉增量同步，整包同步另由 hidesSync 拦下。
        menus.forEach(AbstractContainerMenu::suppressRemoteUpdates);
        inventory.setItem(selected, item);
        player.getAttributes().removeAttributeModifiers(wornModifiers);
        player.getAttributes().addTransientAttributeModifiers(itemModifiers);
        turn(player, yaw, pitch);
        aim = new Aim(player, pos, eye, face);
        try {
            if (crossing) {
                away = new Away(player, home, level);
                new AwayListener(connection, player);
                player.setServerLevel(level);
            }
            if (entity != null) {
                if (attack) attackEntity(player, entity);
                else useOnEntity(player, entity, pos);
            } else {
                var block = BlockPos.containing(pos);
                if (player.serverLevel().mayInteract(player, block)) {
                    var hit = new BlockHitResult(pos, face, block, false);
                    if (attack) attackBlock(player, hit);
                    else useOnBlock(player, hit);
                }
            }
            if (player.containerMenu != player.inventoryMenu && player.containerMenu != menuBefore)
                ((ClickMenu) player.containerMenu).autumnfloods$markRemote();
            // 只点一下：需要按住的动作立刻松开。
            if (!wasUsing && player.isUsingItem()) player.releaseUsingItem();
        } finally {
            if (crossing) {
                returnHome(player);
                player.connection = connection;
                away = previousAway;
            }
            var rest = inventory.getItem(selected);
            inventory.setItem(selected, original);
            player.getAttributes().removeAttributeModifiers(itemModifiers);
            player.getAttributes().addTransientAttributeModifiers(wornModifiers);
            aim = previousAim;
            if (previousAim == null) menus.forEach(AbstractContainerMenu::resumeRemoteUpdates);
            player.setYRot(fromYaw);
            player.setXRot(fromPitch);
            player.setYHeadRot(fromHead);
            // 点击中死亡时原手持物不在死亡掉落里，补掉出来。
            if (player.isDeadOrDying() && !player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
                inventory.setItem(selected, ItemStack.EMPTY);
                player.drop(original, true, false);
            }
            giveBack.accept(rest);
        }
    }

    // 只改服务端朝向；ServerPlayer.lookAt 会发包转动客户端视角，不能用。
    private static void turn(ServerPlayer player, float yaw, float pitch) {
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.setYHeadRot(yaw);
    }

    private static float yawOf(Vec3 look) {
        return (float) Math.toDegrees(Math.atan2(-look.x, look.z));
    }

    private static float pitchOf(Vec3 look) {
        return (float) Math.toDegrees(-Math.asin(look.y));
    }

    // 以下流程对照原版客户端点击与服务端包处理。
    private void attackEntity(ServerPlayer player, Entity entity) {
        // 原版包处理对这几类目标直接踢出玩家，不会进入攻击。
        if (entity instanceof ItemEntity || entity instanceof ExperienceOrb || entity instanceof AbstractArrow) return;
        player.attack(entity);
        player.swing(InteractionHand.MAIN_HAND, true);
    }

    private void useOnEntity(ServerPlayer player, Entity entity, Vec3 hit) {
        var hand = InteractionHand.MAIN_HAND;
        var held = player.getItemInHand(hand).copy();
        var local = hit.subtract(entity.position());
        var result = ForgeHooks.onInteractEntityAt(player, entity, local, hand);
        if (result == null) result = entity.interactAt(player, local, hand);
        if (!result.consumesAction()) result = player.interactOn(entity, hand);
        if (result.consumesAction()) {
            CriteriaTriggers.PLAYER_INTERACTED_WITH_ENTITY.trigger(player, held, entity);
            if (result.shouldSwing()) player.swing(hand, true);
        } else useInHand(player);
    }

    private void useOnBlock(ServerPlayer player, BlockHitResult hit) {
        var hand = InteractionHand.MAIN_HAND;
        var result = player.gameMode.useItemOn(player, player.serverLevel(), player.getItemInHand(hand), hand, hit);
        if (result.shouldSwing()) player.swing(hand, true);
        // 与原版客户端一致：方块上没有结果时接着按“使用物品”处理，桶等靠这一步生效。
        if (!result.consumesAction() && result != InteractionResult.FAIL) {
            // 放方块按点中的面定朝向，用物品则从玩家眼睛看向目标，投掷物才会朝目标飞。
            var look = hit.getLocation().subtract(player.getEyePosition()).normalize();
            turn(player, yawOf(look), pitchOf(look));
            useInHand(player);
        }
    }

    private void useInHand(ServerPlayer player) {
        var hand = InteractionHand.MAIN_HAND;
        var item = player.getItemInHand(hand);
        if (item.isEmpty()) return;
        var result = player.gameMode.useItem(player, player.serverLevel(), item, hand);
        if (result.shouldSwing()) player.swing(hand, true);
    }

    private void attackBlock(ServerPlayer player, BlockHitResult hit) {
        var pos = hit.getBlockPos();
        var level = player.serverLevel();
        // 远处方块靠 GameModeReachClickMixin 放行。
        player.gameMode.handleBlockBreakAction(pos, Action.START_DESTROY_BLOCK, hit.getDirection(), level.getMaxBuildHeight(), 0);
        player.swing(InteractionHand.MAIN_HAND, true);
        if (!level.getBlockState(pos).isAir())
            player.gameMode.handleBlockBreakAction(pos, Action.ABORT_DESTROY_BLOCK, hit.getDirection(), level.getMaxBuildHeight(), 0);
    }
}
