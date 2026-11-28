package com.mcsport.entity;

import com.mcsport.match.BallType;
import com.mcsport.match.MatchManager;
import com.mcsport.match.Team;
import com.mcsport.registry.ModBlocks;
import com.mcsport.registry.ModEntities;
import com.mcsport.registry.ModItems;
import com.mcsport.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

import java.util.UUID;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Physics-driven ball entity. One class backs every {@link BallType}; the type
 * is a synched data value so the renderer picks the right texture and the
 * server-authoritative physics use the right damping values.
 *
 * <p>All movement runs on the server. Clients only interpolate the received
 * position and run the cosmetic rotation locally.</p>
 */
public class SoccerBallEntity extends Entity {

    private static final EntityDataAccessor<Byte> DATA_BALL_TYPE =
            SynchedEntityData.defineId(SoccerBallEntity.class, EntityDataSerializers.BYTE);
    /** Synched big-ball flag from the fun-mode setup option. */
    private static final EntityDataAccessor<Byte> DATA_FUN_BIG =
            SynchedEntityData.defineId(SoccerBallEntity.class, EntityDataSerializers.BYTE);

    /** Shared collision/render radius (0.44 block diameter). */
    public static final double BALL_RADIUS = 0.22D;
    /** Size multiplier while the BIG_BALL fun modifier is active. */
    public static final double BIG_BALL_SCALE = 1.6D;
    private static final double RESTITUTION_MIN = 0.42D;
    private static final int KICK_COOLDOWN_TICKS = 6;

    private int kickCooldown;
    private int goalCooldown;
    private int roofEscapeCooldown;
    private float visualYaw;
    private float visualRoll;
    /**
     * Signed side spin (falso). Positive bends the airborne ball to the left
     * of its travel direction, negative to the right. Set from the kicker's
     * strafe input and decayed every tick while airborne.
     */
    private float spin;
    /** Keeper holding the ball; while non-null the ball follows the carrier and skips physics. */
    private Entity carrier;
    /**
     * Previous-tick ground state, used to detect the exact tick a volleyball
     * lands so the server can award the point only on first contact.
     */
    private boolean wasOnGround;
    /**
     * Volleyball rally bookkeeping: bumped by every deliberate strike so the
     * server can count the 3-touch limit per side, plus the team that struck.
     */
    private int touchSerial;
    private byte touchTeam = (byte) Team.SPECTATOR.ordinal();
    /**
     * Last real player to strike this ball. Server-side only, not synched: it
     * lets goal detection credit the scorer for advancements. A bot touch or
     * a reset clears it so a later own-direction goal is not misattributed.
     */
    private UUID lastPlayerKicker;

    public SoccerBallEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        setNoGravity(false);
    }

    public static SoccerBallEntity spawn(Level level, Vec3 position, BallType type) {
        SoccerBallEntity ball = new SoccerBallEntity(ModEntities.SOCCER_BALL.get(), level);
        ball.setPos(position.x, position.y, position.z);
        ball.setBallType(type);
        level.addFreshEntity(ball);
        return ball;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_BALL_TYPE, (byte) BallType.SOCCER.ordinal());
        this.entityData.define(DATA_FUN_BIG, (byte) 0);
    }

    public boolean isFunBig() {
        return this.entityData.get(DATA_FUN_BIG) != 0;
    }

    public void setFunBig(boolean big) {
        if (isFunBig() != big) {
            this.entityData.set(DATA_FUN_BIG, (byte) (big ? 1 : 0));
            refreshDimensions();
        }
    }

    /** 1.0 normally, {@link #BIG_BALL_SCALE} while the fun modifier is on. */
    public double funScale() {
        return isFunBig() ? BIG_BALL_SCALE : 1.0D;
    }

    /** Collision/render radius after the fun size modifier. */
    public double effectiveRadius() {
        return BALL_RADIUS * funScale();
    }

    private MatchManager matchManager() {
        return MatchManager.get((ServerLevel) level());
    }

    /** Current super-shot multiplier (1.0 unless the fun modifier is on). */
    private double shotFactor() {
        return matchManager().getShotFactor();
    }

    public BallType getBallType() {
        return BallType.byOrdinal(this.entityData.get(DATA_BALL_TYPE));
    }

    public void setBallType(BallType type) {
        this.entityData.set(DATA_BALL_TYPE, (byte) type.ordinal());
    }

    @Override
    public void tick() {
        if (!level().isClientSide) {
            serverTick();
        } else {
            clientTick();
        }
    }

    private void serverTick() {
        if (tickCount == 1) {
            // The fun-mode size flag is fixed for the match; read it once so
            // clients get it through the synched entity data automatically.
            setFunBig(MatchManager.get((ServerLevel) level()).isBigBall());
        }
        if (kickCooldown > 0) {
            kickCooldown--;
        }
        if (goalCooldown > 0) {
            goalCooldown--;
        }
        if (tickCarry()) {
            return;
        }
        applyKicks();
        if (this.isInWater()) {
            setDeltaMovement(getDeltaMovement().scale(0.85D).add(0.0D, 0.04D, 0.0D));
        } else {
            setDeltaMovement(getDeltaMovement().add(0.0D,
                    -getBallType().getGravity() * matchManager().getGravityFactor(), 0.0D));
        }
        applySpin();
        moveControlled();
        if (onGround()) {
            setDeltaMovement(getDeltaMovement().multiply(
                    getBallType().getGroundFriction(), 1.0D, getBallType().getGroundFriction()));
        }
        rescueFromGoalRoof();
        if (getDeltaMovement().lengthSqr() < 0.0008D && onGround()) {
            setDeltaMovement(Vec3.ZERO);
        }
        if (tickCount % 200 == 0 && getDeltaMovement().lengthSqr() < 0.0001D) {
            BlockPos below = blockPosition().below();
            if (!level().getBlockState(below).isAir()
                    && !level().getBlockState(below).getFluidState().isEmpty()) {
                discard();
            }
        }
    }

    private void clientTick() {
        // Record previous position before vanilla interpolation below.
        this.xo = getX();
        this.yo = getY();
        this.zo = getZ();
        double horizontalSpeed = Math.sqrt(getDeltaMovement().x * getDeltaMovement().x
                + getDeltaMovement().z * getDeltaMovement().z);
        visualRoll = (float) ((visualRoll + horizontalSpeed * 42.0D) % 360.0D);
        setPos(getX() + getDeltaMovement().x, getY() + getDeltaMovement().y,
                getZ() + getDeltaMovement().z);
    }

    public float getVisualRoll() {
        return visualRoll;
    }

    /** Renderer hook; the roll is already advanced per client tick. */
    public float getVisualRoll(float partialTick) {
        return visualRoll;
    }

    public float getVisualYaw() {
        return visualYaw;
    }

    // ------------------------------------------------------------------
    // Goalkeeper carry (catch) and free-kick placement
    // ------------------------------------------------------------------

    public boolean isCarried() {
        return carrier != null;
    }

    public Entity getCarrier() {
        return carrier;
    }

    /** Attaches the ball to a keeper's hands: physics stop and it follows them. */
    public void startCarry(Entity entity) {
        this.carrier = entity;
        setDeltaMovement(Vec3.ZERO);
        kickCooldown = Math.max(kickCooldown, 30);
        hasImpulse = true;
    }

    /** Drops the ball from the keeper's hands with the given throw velocity. */
    public void releaseCarry(Vec3 throwVelocity) {
        if (carrier == null) {
            return;
        }
        Entity holder = carrier;
        carrier = null;
        visualYaw = holder.getYRot();
        spin = 0.0F;
        setDeltaMovement(throwVelocity);
        kickCooldown = 10;
        hasImpulse = true;
        level().playSound(null, blockPosition(), ModSounds.KICK.get(),
                SoundSource.PLAYERS, 0.9F, 0.8F);
    }

    /**
     * Parks the ball at a fixed point for a set piece (free kick). Clears any
     * carrier, zeros velocity and arms cooldowns so nobody can touch it early.
     */
    public void placeAt(Vec3 position) {
        carrier = null;
        moveTo(position.x, position.y, position.z, 0.0F, 0.0F);
        setDeltaMovement(Vec3.ZERO);
        spin = 0.0F;
        hasImpulse = true;
        kickCooldown = 25;
        goalCooldown = 40;
    }

    /** @return true while carried, in which case the normal physics tick is skipped. */
    private boolean tickCarry() {
        if (carrier == null) {
            return false;
        }
        if (!carrier.isAlive() || carrier.isRemoved()) {
            carrier = null;
            return false;
        }
        setPos(carrier.getX(), carrier.getY() + 1.15D, carrier.getZ());
        setDeltaMovement(Vec3.ZERO);
        setOnGround(false);
        return true;
    }

    private void applyKicks() {
        if (carrier != null) {
            return;
        }
        AABB searchBox = getBoundingBox().inflate(1.2D);
        for (LivingEntity entity : level().getEntitiesOfClass(LivingEntity.class, searchBox)) {
            if (entity.isSpectator() || !entity.isAlive()) {
                continue;
            }
            // Bots have their own kick logic in NpcPlayGoal; avoid double impulses.
            if (entity instanceof SoccerNpcEntity) {
                continue;
            }
            AABB entityBox = entity.getBoundingBox();
            if (!entityBox.intersects(getBoundingBox().inflate(0.35D))) {
                continue;
            }
            if (kickCooldown > 0 && entity instanceof Player) {
                continue;
            }
            double power = entity.isSprinting() ? 1.55D : 1.0D;
            double yawRad = Math.toRadians(entity.getYRot());
            double forwardX = -Math.sin(yawRad);
            double forwardZ = Math.cos(yawRad);
            double speed = 0.55D * power * shotFactor();
            Vec3 impulse = new Vec3(forwardX * speed,
                    entity.isShiftKeyDown() ? 0.12D : 0.32D * power,
                    forwardZ * speed);
            setDeltaMovement(getDeltaMovement().add(impulse));
            visualYaw = entity.getYRot();
            if (entity instanceof Player) {
                kickCooldown = KICK_COOLDOWN_TICKS;
            }
            level().playSound(null, blockPosition(), ModSounds.KICK.get(),
                    SoundSource.PLAYERS, 0.7F, 0.9F + random.nextFloat() * 0.2F);
        }
    }

    public int getKickCooldown() {
        return kickCooldown;
    }

    /**
     * Magnus effect: an airborne spinning ball curves perpendicular to its
     * travel. Grounded balls roll straight (spin only decays), matching the
     * reference "ok tuşlarıyla falso" feel where curl applies to shots and
     * lifted passes.
     */
    private void applySpin() {
        if (spin == 0.0F || onGround()) {
            if (spin != 0.0F && onGround()) {
                spin *= 0.6F;
            }
            return;
        }
        Vec3 velocity = getDeltaMovement();
        Vec3 flat = new Vec3(velocity.x, 0.0D, velocity.z);
        if (flat.lengthSqr() < 0.01D) {
            return;
        }
        Vec3 leftNormal = new Vec3(-flat.z, 0.0D, flat.x).normalize();
        setDeltaMovement(velocity.add(leftNormal.scale(spin * 0.045D)));
        spin *= 0.94F;
        if (Math.abs(spin) < 0.01F) {
            spin = 0.0F;
        }
    }

    /** Stores side spin from a player's strafe input (A/D while kicking). */
    public void applyPlayerSpin(Player player) {
        this.spin = Mth.clamp(player.xxa, -1.0F, 1.0F) * 0.9F;
    }

    public int getGoalCooldown() {
        return goalCooldown;
    }

    /**
     * Full-power kick, usually from a left click. {@code power} is expected in a
     * 0..1.5 range (attack strength, up-scaled while sprinting).
     */
    public void kick(Player player, float power) {
        if (kickCooldown > 0 || !isAlive() || carrier != null) {
            return;
        }
        if (getBallType() == BallType.VOLLEYBALL) {
            // A volleyball is struck up and over the net: aim along the player's
            // horizontal facing. Power trades height for pace — a soft tap lobs
            // high and lands short, a full swing drives a flatter, deeper ball.
            Vec3 look = player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0.0D, look.z);
            if (flat.lengthSqr() < 1.0E-6D) {
                flat = new Vec3(-Math.sin(Math.toRadians(player.getYRot())), 0.0D,
                        Math.cos(Math.toRadians(player.getYRot())));
            }
            flat = flat.normalize();
            double swing = Mth.clamp(power, 0.1F, 1.5F);
            double lift = 0.46D + swing * 0.06D;
            double speed = 0.10D + swing * 0.24D;
            setDeltaMovement(flat.x * speed, lift, flat.z * speed);
            visualYaw = player.getYRot();
            spin = 0.0F;
            lastPlayerKicker = player.getUUID();
            recordTouch(player);
            kickCooldown = KICK_COOLDOWN_TICKS;
            hasImpulse = true;
            level().playSound(null, this, ModSounds.KICK.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            return;
        }
        Vec3 look = player.getLookAngle();
        double clamped = Mth.clamp(power, 0.1F, 1.5F);
        double speed = (0.55D + clamped * 1.35D) * shotFactor();
        double upward = 0.22D + Math.max(0.0D, look.y) * 0.45D;
        setDeltaMovement(look.x * speed, upward, look.z * speed);
        visualYaw = player.getYRot();
        applyPlayerSpin(player);
        lastPlayerKicker = player.getUUID();
        recordTouch(player);
        kickCooldown = KICK_COOLDOWN_TICKS;
        hasImpulse = true;
        level().playSound(null, this, ModSounds.KICK.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Gentle pass from a non-sneaking right click. */
    public void softTouch(Player player) {
        if (kickCooldown > 0 || !isAlive() || carrier != null) {
            return;
        }
        Vec3 look = player.getLookAngle();
        double factor = shotFactor();
        setDeltaMovement(look.x * 0.75D * factor, 0.18D, look.z * 0.75D * factor);
        lastPlayerKicker = player.getUUID();
        recordTouch(player);
        visualYaw = player.getYRot();
        applyPlayerSpin(player);
        kickCooldown = KICK_COOLDOWN_TICKS;
        hasImpulse = true;
        level().playSound(null, this, ModSounds.KICK.get(), SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    /** Sneak + right click: collect the ball back into the inventory. */
    public void pickUp(Player player) {
        if (level().isClientSide || carrier != null) {
            return;
        }
        ItemStack stack = new ItemStack(switch (getBallType()) {
            case BASKETBALL -> ModItems.BASKETBALL.get();
            case VOLLEYBALL -> ModItems.VOLLEYBALL.get();
            default -> ModItems.SOCCER_BALL.get();
        });
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        level().playSound(null, this, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.4F);
        discard();
    }

    /** Called by the NPC brain when a bot reaches the ball. */
    public void kickFromMob(LivingEntity mob, Vec3 direction) {
        kickFromMob(mob, direction, 1.05D, 0.24D);
    }

    /**
     * Full-control variant used by the tactical brain: passes use a gentler
     * speed, clearances and shots a stronger one. The upward component keeps
     * the ball on the turf instead of launching it.
     */
    public void kickFromMob(LivingEntity mob, Vec3 direction, double speed, double upward) {
        if (kickCooldown > 0 || !isAlive() || carrier != null || direction.lengthSqr() < 1.0E-6D) {
            return;
        }
        Vec3 dir = direction.normalize();
        double boosted = speed * shotFactor();
        setDeltaMovement(dir.x * boosted, upward + Math.max(0.0D, -dir.y) * 0.2D, dir.z * boosted);
        visualYaw = mob.getYRot();
        // Bot strikes are straight: do not inherit curl from a player's shot.
        spin = 0.0F;
        // A bot touch breaks the player's scoring attribution chain.
        lastPlayerKicker = null;
        recordTouch(mob);
        kickCooldown = 8;
        hasImpulse = true;
        level().playSound(null, this, ModSounds.KICK.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
    }

    /**
     * Arced shot toward an elevated target (basketball hoop). The horizontal
     * velocity aims at the target while {@code arc} supplies the lob, so the
     * ball visibly flies over defenders and drops onto the rim.
     */
    public void shootAt(LivingEntity mob, Vec3 target, double speed, double arc) {
        if (!isAlive() || carrier != null) {
            return;
        }
        Vec3 diff = target.subtract(position());
        Vec3 horizontal = new Vec3(diff.x, 0.0D, diff.z);
        if (horizontal.lengthSqr() < 1.0E-6D) {
            horizontal = new Vec3(-Math.sin(Math.toRadians(mob.getYRot())), 0.0D,
                    Math.cos(Math.toRadians(mob.getYRot())));
        }
        Vec3 dir = horizontal.normalize();
        double boosted = speed * shotFactor();
        setDeltaMovement(dir.x * boosted, arc, dir.z * boosted);
        visualYaw = mob.getYRot();
        spin = 0.0F;
        recordTouch(mob);
        kickCooldown = 10;
        hasImpulse = true;
        level().playSound(null, this, ModSounds.KICK.get(), SoundSource.PLAYERS, 1.0F, 0.85F);
    }

    /**
     * Basketball dribble: a small forward-and-up nudge applied while the bot
     * runs with the ball. The existing bounce physics return the ball to the
     * ground, producing a visible bounce-carry rhythm. Deliberately bypasses
     * the kick cooldown because it is an AI-timed contact, not a shot.
     */
    public void dribbleBounce(Vec3 direction) {
        if (!isAlive() || carrier != null) {
            return;
        }
        Vec3 dir = new Vec3(direction.x, 0.0D, direction.z);
        if (dir.lengthSqr() < 1.0E-6D) {
            return;
        }
        dir = dir.normalize();
        setDeltaMovement(dir.x * 0.62D, 0.46D, dir.z * 0.62D);
        spin = 0.0F;
        hasImpulse = true;
    }

    /**
     * Volleyball strike: sends the ball on a high arc toward {@code target}
     * (usually a point in the opponent court) so it clears the 2-block net.
     * Used by both players and the bot brain for the same satisfying bump.
     */
    public void volleyStrike(LivingEntity mob, Vec3 target) {
        if (kickCooldown > 0 || !isAlive() || carrier != null) {
            return;
        }
        Vec3 offset = new Vec3(target.x - position().x, 0.0D, target.z - position().z);
        if (offset.lengthSqr() < 1.0E-6D) {
            return;
        }
        double dist = offset.length();
        Vec3 flat = offset.normalize();
        // True parabola: flight time scales with distance so the apex always
        // clears the 2-block net (needs the ball centre ~2.03 above rest) and
        // the ball lands on the target depth instead of sailing out.
        double flight = Mth.clamp(dist * 2.8D, 32.0D, 38.0D);
        double lift = 0.014D * flight + 0.04D;
        double speed = dist / flight;
        setDeltaMovement(flat.x * speed, lift, flat.z * speed);
        visualYaw = mob.getYRot();
        spin = 0.0F;
        lastPlayerKicker = mob instanceof Player player ? player.getUUID() : null;
        recordTouch(mob);
        kickCooldown = 10;
        hasImpulse = true;
        level().playSound(null, this, ModSounds.KICK.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    /**
     * Bumps the volleyball touch serial and remembers which side struck the
     * ball; the MatchManager counts consecutive touches off this to enforce
     * the 3-touch limit. Safe to call from every sport — football simply
     * never reads the counters.
     */
    private void recordTouch(LivingEntity mob) {
        touchSerial++;
        if (mob != null && mob.level() instanceof ServerLevel serverLevel) {
            touchTeam = (byte) MatchManager.get(serverLevel).teamOf(mob).ordinal();
        }
    }

    /** Monotonic strike counter; the manager diffs it to spot new touches. */
    public int getTouchSerial() {
        return touchSerial;
    }

    /** Side that struck the ball most recently. */
    public Team getTouchTeam() {
        return Team.byOrdinal(touchTeam);
    }

    /**
     * Returns true exactly once, on the tick the ball transitions from airborne
     * to the ground. The volleyball scoring logic consumes this so a ball that
     * bounces or rests never counts more than one point.
     */
    public boolean consumeLanding() {
        boolean landed = onGround() && !wasOnGround;
        wasOnGround = onGround();
        return landed;
    }

    /** Called by the goal detector after a scored goal to move the ball out. */
    public void resetTo(BlockPos pos) {
        // BlockPos y is the air block above the ground; lift the centre so the
        // bottom (centre - radius) rests exactly on the ground surface instead
        // of spawning embedded inside the turf and tunnelling through it.
        carrier = null;
        moveTo(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 0.0F, 0.0F);
        setDeltaMovement(Vec3.ZERO);
        spin = 0.0F;
        lastPlayerKicker = null;
        hasImpulse = true;
        kickCooldown = 10;
        goalCooldown = 60;
    }

    public UUID getLastPlayerKicker() {
        return lastPlayerKicker;
    }

    /** Used when a ball item is thrown: the thrower is its first striker. */
    public void setLastPlayerKicker(UUID uuid) {
        this.lastPlayerKicker = uuid;
    }

    /** CollisionGetter#getCollisions returns an Iterable in 1.20.1; wrap it as a Stream. */
    private Stream<VoxelShape> collisionStream(AABB swept) {
        return StreamSupport.stream(level().getCollisions(this, swept).spliterator(), false);
    }

    private void moveControlled() {
        Vec3 movement = getDeltaMovement();
        AABB box = getBoundingBox();
        // Vertical displacement for this tick. The floor/ceiling branches below
        // zero it because their snap to the surface already represents the
        // movement; in free flight it is what actually carries the ball up and
        // down (the server used to skip it, so launches only existed on the
        // client and every ball slid along the ground).
        double dy = movement.y;

        // Vertical collision: floor and ceiling. Filters are containment-safe:
        // a shape is considered even when the ball is already partly inside it,
        // which is what prevents the "ball falls through the ground" tunnelling.
        if (movement.y <= 0.0D) {
            final AABB current = box;
            AABB swept = current.expandTowards(0.0D, movement.y, 0.0D);
            // Rest on the highest surface the ball is entering (shape top, not
            // block base): a line carpet then becomes a floor the ball sits ON
            // instead of a shape the ball is wedged inside, which used to make
            // every ball on a marking shake itself to death.
            double floor = collisionStream(swept)
                    .map(shape -> shape.bounds().maxY).filter(y -> y <= current.maxY)
                    .max(Double::compare).orElse(Double.NEGATIVE_INFINITY);
            if (floor != Double.NEGATIVE_INFINITY) {
                setPos(getX(), floor + effectiveRadius(), getZ());
                if (Math.abs(movement.y) > RESTITUTION_MIN) {
                    setDeltaMovement(getDeltaMovement().x,
                            -movement.y * getBallType().getBounceDamping(), getDeltaMovement().z);
                    spawnBounceEffects(floor);
                } else {
                    setDeltaMovement(getDeltaMovement().x, 0.0D, getDeltaMovement().z);
                }
                this.setOnGround(true);
                dy = 0.0D;
                movement = getDeltaMovement();
                box = getBoundingBox();
            } else {
                this.setOnGround(false);
            }
        } else {
            final AABB current = box;
            AABB swept = current.expandTowards(0.0D, movement.y, 0.0D);
            // Only shapes that START above the ball's underside count as a
            // ceiling. Ground blocks, line carpets and anything sitting at
            // floor level are what the ball rests on, not what it flies into;
            // treating them as a roof inverted the launch velocity and pinned
            // every strike to the turf.
            double ceiling = collisionStream(swept)
                    .map(shape -> shape.bounds())
                    .filter(bounds -> bounds.minY > current.minY)
                    .map(bounds -> bounds.maxY)
                    .min(Double::compare).orElse(Double.POSITIVE_INFINITY);
            if (ceiling != Double.POSITIVE_INFINITY) {
                setPos(getX(), ceiling - effectiveRadius(), getZ());
                setDeltaMovement(getDeltaMovement().x,
                        -movement.y * getBallType().getBounceDamping(), getDeltaMovement().z);
                dy = 0.0D;
                movement = getDeltaMovement();
                box = getBoundingBox();
            } else if (getBallType() == BallType.VOLLEYBALL) {
                // Volleyball arcs must keep their horizontal speed: ground
                // drag only applies while the ball is actually touching the
                // floor. Football keeps its ground-hugging feel (drag stays
                // on through the rise, exactly as before).
                this.setOnGround(false);
            }
        }

        // Horizontal collision: walls (and goal posts behave like walls here).
        double[] horizontal = resolveHorizontal(box, movement);
        setPos(getX() + horizontal[0], getY() + dy, getZ() + horizontal[1]);

        // Last-resort escape: if the ball is still embedded in a solid block
        // (e.g. spawned inside terrain), lift it up until the box is clear.
        int escapeAttempts = 0;
        while (!level().noCollision(this, getBoundingBox()) && escapeAttempts < 4) {
            setPos(getX(), getY() + 0.25D, getZ());
            escapeAttempts++;
        }
    }

    /**
     * The multi-block goal has solid crossbar/back-net rows and the basketball
     * hoop has a solid backboard, so a high ball can land and rest on top of
     * the structure instead of returning to the pitch. Whenever the ball is
     * grounded directly on one of those blocks, pop it back toward the field
     * centre with a short cooldown so it can never get stuck on the roof.
     */
    private void rescueFromGoalRoof() {
        if (roofEscapeCooldown > 0) {
            roofEscapeCooldown--;
            return;
        }
        if (!onGround() || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockState below = level().getBlockState(blockPosition().below());
        boolean onGoalStructure = below.is(ModBlocks.GOAL_POST.get())
                || below.is(ModBlocks.GOAL_NET.get())
                || below.is(Blocks.WHITE_CONCRETE);
        if (!onGoalStructure) {
            return;
        }
        BlockPos center = MatchManager.get(serverLevel).getFieldCenter();
        if (center == null) {
            return;
        }
        Vec3 inward = new Vec3(center.getX() + 0.5D - getX(), 0.0D,
                center.getZ() + 0.5D - getZ());
        if (inward.lengthSqr() < 1.0E-4D) {
            return;
        }
        inward = inward.normalize();
        setDeltaMovement(inward.x * 0.85D, 0.55D, inward.z * 0.85D);
        roofEscapeCooldown = 25;
        hasImpulse = true;
        level().playSound(null, blockPosition(), ModSounds.BOUNCE.get(),
                SoundSource.NEUTRAL, 0.8F, 0.8F);
    }

    private double[] resolveHorizontal(AABB box, Vec3 movement) {
        double moveX = movement.x;
        double moveZ = movement.z;
        if (moveX != 0.0D) {
            final AABB current = box;
            AABB swept = current.expandTowards(moveX, 0.0D, 0.0D);
            double limit = moveX > 0.0D
                    ? collisionStream(swept).map(shape -> shape.bounds().maxX)
                            .filter(x -> x >= current.minX).min(Double::compare).orElse(Double.POSITIVE_INFINITY)
                    : collisionStream(swept).map(shape -> shape.bounds().minX)
                            .filter(x -> x <= current.maxX).max(Double::compare).orElse(Double.NEGATIVE_INFINITY);
            if (moveX > 0.0D && limit != Double.POSITIVE_INFINITY) {
                moveX = limit - current.maxX - 0.001D;
                setDeltaMovement(-getDeltaMovement().x * getBallType().getWallDamping(),
                        getDeltaMovement().y, getDeltaMovement().z);
            } else if (moveX < 0.0D && limit != Double.NEGATIVE_INFINITY) {
                moveX = limit - current.minX + 0.001D;
                setDeltaMovement(-getDeltaMovement().x * getBallType().getWallDamping(),
                        getDeltaMovement().y, getDeltaMovement().z);
            }
        }
        if (moveZ != 0.0D) {
            // X movement may have repositioned the entity; re-read the box as a final snapshot.
            final AABB current = getBoundingBox();
            AABB swept = current.expandTowards(0.0D, 0.0D, moveZ);
            double limit = moveZ > 0.0D
                    ? collisionStream(swept).map(shape -> shape.bounds().maxZ)
                            .filter(z -> z >= current.minZ).min(Double::compare).orElse(Double.POSITIVE_INFINITY)
                    : collisionStream(swept).map(shape -> shape.bounds().minZ)
                            .filter(z -> z <= current.maxZ).max(Double::compare).orElse(Double.NEGATIVE_INFINITY);
            if (moveZ > 0.0D && limit != Double.POSITIVE_INFINITY) {
                moveZ = limit - current.maxZ - 0.001D;
                setDeltaMovement(getDeltaMovement().x, getDeltaMovement().y,
                        -getDeltaMovement().z * getBallType().getWallDamping());
            } else if (moveZ < 0.0D && limit != Double.NEGATIVE_INFINITY) {
                moveZ = limit - current.minZ + 0.001D;
                setDeltaMovement(getDeltaMovement().x, getDeltaMovement().y,
                        -getDeltaMovement().z * getBallType().getWallDamping());
            }
        }
        return new double[]{moveX, moveZ};
    }

    private void spawnBounceEffects(double floorY) {
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockState below = level().getBlockState(BlockPos.containing(getX(), floorY - 0.1D, getZ()));
        if (below.isAir()) {
            return;
        }
        serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below),
                getX(), floorY + 0.05D, getZ(), 6, 0.15D, 0.05D, 0.15D, 0.02D);
        level().playSound(null, blockPosition(), ModSounds.BOUNCE.get(),
                SoundSource.NEUTRAL, 0.6F, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putByte("BallType", (byte) getBallType().ordinal());
        tag.putFloat("Roll", visualRoll);
        tag.putInt("KickCooldown", kickCooldown);
        tag.putInt("GoalCooldown", goalCooldown);
        tag.putFloat("Spin", spin);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setBallType(BallType.byOrdinal(tag.contains("BallType") ? tag.getByte("BallType") : 0));
        visualRoll = tag.getFloat("Roll");
        kickCooldown = tag.getInt("KickCooldown");
        goalCooldown = tag.getInt("GoalCooldown");
        spin = tag.contains("Spin") ? tag.getFloat("Spin") : 0.0F;
    }

    @Override
    protected AABB makeBoundingBox() {
        double radius = effectiveRadius();
        return new AABB(
                getX() - radius, getY() - radius, getZ() - radius,
                getX() + radius, getY() + radius, getZ() + radius);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return !isRemoved();
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
