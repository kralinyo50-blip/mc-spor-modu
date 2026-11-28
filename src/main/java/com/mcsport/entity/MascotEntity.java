package com.mcsport.entity;

import com.mcsport.match.Team;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/**
 * Light-hearted team mascot that wanders the stands during a match. It is
 * invulnerable and saves with the chunk so it survives restarts; the field
 * lifecycle owns spawning and dedupes stale mascots on rebuild. The colour
 * comes from the team it supports (red or blue), which the renderer turns
 * into the matching mascot skin.
 */
public class MascotEntity extends PathfinderMob {

    private static final EntityDataAccessor<Byte> DATA_COLOUR =
            SynchedEntityData.defineId(MascotEntity.class, EntityDataSerializers.BYTE);

    /** Sync tick counter used for a tiny idle bob in the renderer. */
    private int hopCooldown;
    /** Where this mascot was spawned; it never wanders far from the stand. */
    private net.minecraft.core.BlockPos homePos;

    public MascotEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_COLOUR, (byte) Team.RED.ordinal());
    }

    @Override
    protected void registerGoals() {
        // A relaxed wander plus looking at nearby fans; no aggression, no panic.
        this.goalSelector.addGoal(1, new RandomStrollGoal(this, 0.6D));
        this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 6.0F));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    /** 0 = red supporter, 1 = blue supporter. */
    public Team getMascotTeam() {
        return Team.byOrdinal(this.entityData.get(DATA_COLOUR));
    }

    public void setMascotTeam(Team team) {
        this.entityData.set(DATA_COLOUR, (byte) team.ordinal());
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            // Occasional happy hop so the mascot reads as lively, not a statue.
            if (hopCooldown > 0) {
                hopCooldown--;
            } else if (onGround() && random.nextFloat() < 0.04F) {
                setDeltaMovement(getDeltaMovement().x, 0.42D, getDeltaMovement().z);
                hasImpulse = true;
                hopCooldown = 18 + random.nextInt(40);
            }
            // Keep the mascot in front of its stand: if a long wander drifts
            // it more than a few blocks from the spawn point, stroll back.
            if (homePos == null) {
                homePos = blockPosition();
            } else {
                double homeDx = homePos.getX() + 0.5D - getX();
                double homeDy = homePos.getY() - getY();
                double homeDz = homePos.getZ() + 0.5D - getZ();
                if (homeDx * homeDx + homeDy * homeDy + homeDz * homeDz > 144.0D
                        && onGround() && getNavigation().isDone()) {
                    getNavigation().moveTo(homePos.getX() + 0.5D, homePos.getY(),
                            homePos.getZ() + 0.5D, 0.6D);
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        // Saved with the chunk so the sideline mascot survives restarts;
        // ensureMascots() discards stale ones before spawning a fresh pair.
        return true;
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Colour")) {
            setMascotTeam(Team.byOrdinal(tag.getByte("Colour")));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        tag.putByte("Colour", (byte) getMascotTeam().ordinal());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
