package com.vizpasjuste.mechanicalcrafterpreview;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A blueprint on a wall, like a 1x1 painting. Everyone sees their own pinned recipe on it. */
public class HangingBlueprint extends HangingEntity {
    /** The item that was hung, so that taking it down gives back the same one (name included). */
    private static final EntityDataAccessor<ItemStack> ITEM =
            SynchedEntityData.defineId(HangingBlueprint.class, EntityDataSerializers.ITEM_STACK);
    private static final double DEPTH = 1 / 16D;

    public HangingBlueprint(EntityType<? extends HangingBlueprint> type, Level level) {
        super(type, level);
    }

    HangingBlueprint(Level level, BlockPos pos, Direction facing, ItemStack item) {
        super(MechanicalCrafterPreview.HANGING_BLUEPRINT.get(), level, pos);
        entityData.set(ITEM, item);
        setDirection(facing);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, new ItemStack(MechanicalCrafterPreview.blueprint(BlueprintSize.FIVE)));
    }

    public ItemStack getItem() {
        return entityData.get(ITEM);
    }

    /** Takes the board off the wall. Not while sneaking: holding the click that hung it would take it straight back. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive() || !level().mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide && !isRemoved()) {
            ItemStack item = getItem().copy();
            discard();
            playSound(SoundEvents.PAINTING_BREAK, 1, 1);
            if (player.hasInfiniteMaterials() && player.getInventory().contains(item)) {
                return InteractionResult.SUCCESS;
            }
            if (player.getItemInHand(hand).isEmpty()) {
                player.setItemInHand(hand, item);
            } else if (!player.getInventory().add(item)) {
                player.drop(item, false);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Hit by a player or something else, or the wall is gone. */
    @Override
    public void dropItem(@Nullable Entity breaker) {
        if (!level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            return;
        }
        playSound(SoundEvents.PAINTING_BREAK, 1, 1);
        if (!(breaker instanceof Player player && player.hasInfiniteMaterials())) {
            spawnAtLocation(getItem().copy());
        }
    }

    @Override
    public void playPlacementSound() {
        playSound(SoundEvents.PAINTING_PLACE, 1, 1);
    }

    @Override
    public ItemStack getPickResult() {
        return getItem().copy();
    }

    @Override
    protected AABB calculateBoundingBox(BlockPos pos, Direction facing) {
        Vec3 center = Vec3.atCenterOf(pos).relative(facing, (DEPTH - 1) / 2);
        boolean alongX = facing.getAxis() == Direction.Axis.X;
        return AABB.ofSize(center, alongX ? DEPTH : 1, 1, alongX ? 1 : DEPTH);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Facing", (byte) direction.get2DDataValue());
        tag.put("Item", getItem().save(registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Item", Tag.TAG_COMPOUND)) {
            ItemStack.parse(registryAccess(), tag.getCompound("Item")).ifPresent(item -> entityData.set(ITEM, item));
        }
        setDirection(Direction.from2DDataValue(tag.getByte("Facing")));
    }

    // The rest is the same as in vanilla's Painting: the position is the block's, and the direction is sent on spawning.

    @Override
    public void moveTo(double x, double y, double z, float yRot, float xRot) {
        setPos(x, y, z);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        setPos(x, y, z);
    }

    @Override
    public Vec3 trackingPosition() {
        return Vec3.atLowerCornerOf(pos);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entity) {
        return new ClientboundAddEntityPacket(this, direction.get3DDataValue(), getPos());
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDirection(Direction.from3DDataValue(packet.getData()));
    }
}
