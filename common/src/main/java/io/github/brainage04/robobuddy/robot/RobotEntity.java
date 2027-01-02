package io.github.brainage04.robobuddy.robot;

import io.github.brainage04.pathfinding.PlayerMotion.Input;
import io.github.brainage04.robobuddy.registry.ModComponents;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.registry.ModParticles;
import io.github.brainage04.robobuddy.registry.ModSounds;
import io.github.brainage04.robobuddy.registry.ModStats;
import io.github.brainage04.robobuddy.registry.ModTriggers;
import io.github.brainage04.robobuddy.robot.goal.RobotFollowGoal;
import io.github.brainage04.robobuddy.robot.goal.RobotGuardTargetGoal;
import io.github.brainage04.robobuddy.robot.goal.RobotHomeGoal;
import io.github.brainage04.robobuddy.robot.goal.RobotWorkGoal;
import io.github.brainage04.robobuddy.robot.navigation.RobotControls;
import io.github.brainage04.robobuddy.robot.navigation.RobotNavigation;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A tamed robot that follows its owner like a wolf and, in {@link EnumRobotMode#WORK}, sorts
 * chests, collects items and tends crops around the spot where it was put to work.
 */
public final class RobotEntity extends TamableAnimal implements ContainerUser, InventoryCarrier {
    public static final int POUCH_SIZE = 9;
    public static final int WORK_RADIUS = 12;
    public static final int WORK_RADIUS_VERTICAL = 5;
    public static final float MAX_HEALTH = 30.0F;
    public static final double MOVEMENT_SPEED = 0.34;
    public static final int EVENT_ABSORB_PARTICLES = 126;

    private static final int PRIORITY_SURVIVE = 1;
    private static final int PRIORITY_SIT = 2;
    private static final int PRIORITY_AVOID_CREEPER = 3;
    private static final int PRIORITY_MELEE = 4;
    private static final int PRIORITY_WORK = 5;
    private static final int PRIORITY_FOLLOW = 6;
    private static final int PRIORITY_HOME = 7;
    private static final int PRIORITY_STROLL = 8;
    private static final int PRIORITY_LOOK = 9;
    private static final int TARGET_PRIORITY_GUARD = 4;
    private static final int TARGET_PRIORITY_HURT_BY = 3;
    private static final double PANIC_SPEED = 1.5;
    private static final double CREEPER_AVOID_SPRINT_SPEED = 1.2;
    private static final float EAT_VOLUME = 0.6F;
    private static final int NO_DYE = -1;
    public static final int HURT_FACE_TICKS = 50;
    private static final int TEAR_INTERVAL_TICKS = 4;
    private static final int TEAR_COUNT = 2;
    private static final double TEAR_HEIGHT_FRACTION = 0.8;
    private static final double TEAR_SPREAD = 0.12;
    private static final double TEAR_SPEED = 0.0;
    private static final int HURT_SPARK_COUNT = 8;
    private static final int HURT_SMOKE_COUNT = 4;
    private static final float STEP_VOLUME = 0.6F;
    private static final double SLEEP_Z_SPREAD_XZ = 0.15;
    private static final double SLEEP_Z_SPREAD_Y = 0.1;
    private static final double SMOKE_HEIGHT_FRACTION = 0.7;
    private static final double SMOKE_SPREAD = 0.15;
    private static final double SMOKE_SPEED = 0.01;
    private static final double SPARK_HEIGHT_FRACTION = 0.6;
    private static final double SPARK_SPREAD = 0.2;
    private static final double SPARK_SPEED = 0.1;
    private static final double ABSORB_PARTICLE_SPREAD = 0.6;
    private static final double ABSORB_PARTICLE_RISE = 0.05;
    private static final double ATTACK_DAMAGE = 5.0;
    private static final double ARMOR = 4.0;
    private static final double KNOCKBACK_RESISTANCE = 0.3;
    private static final double FOLLOW_RANGE = 32.0;
    private static final double STEP_HEIGHT = 1.0;
    private static final float PLAYER_STEP_HEIGHT = 0.6F;
    private static final float PLAYER_SPRINT_AIR_SPEED = 0.025999999F;
    private static final float MINOR_COLLISION_ANGLE = 0.13962634F;
    private static final double EDGE_STEP = 0.05;
    private static final float STILL_MOVEMENT_SQR = 1.0E-5F;
    private static final double BOX_MARGIN = 1.0E-7;
    private static final float LOW_HEALTH_FRACTION = 0.3F;
    private static final float SIT_DISTANCE_START = 8.0F;
    private static final float FOLLOW_STOP_DISTANCE = 2.5F;
    private static final double FOLLOW_SPEED = 1.15;
    private static final double MELEE_SPEED = 1.25;
    private static final double STROLL_SPEED = 0.8;
    private static final float LOOK_DISTANCE = 8.0F;
    private static final double CREEPER_AVOID_DISTANCE = 6.0;
    private static final double CREEPER_SAFE_DISTANCE_FROM_OWNER_SQR = 49.0;
    private static final double CONTAINER_INTERACTION_RANGE = 3.0;
    private static final int WORK_FACE_LINGER_TICKS = 40;
    private static final int EAT_TICKS = 24;
    private static final int HAPPY_TICKS = 50;
    private static final int CURIOUS_TICKS = 70;
    private static final int CURIOUS_ODDS = 240;
    private static final double CURIOUS_RANGE = 8.0;
    private static final int SLEEP_AFTER_STAY_TICKS = 200;
    private static final double WAKE_DISTANCE_SQR = 9.0;
    private static final double GREET_FAR_SQR = 144.0;
    private static final double GREET_NEAR_SQR = 36.0;
    private static final int LOW_HEALTH_FX_INTERVAL = 25;
    private static final int SLEEP_Z_INTERVAL = 30;
    private static final int PARTICLE_COUNT_SMALL = 4;
    private static final int PARTICLE_COUNT_HEAL = 8;
    private static final float CHIME_BASE_PITCH = 1.0F;
    private static final float FOLLOW_PITCH = 1.3F;
    private static final float STAY_PITCH = 0.7F;
    private static final float HEAL_PITCH_VARIATION = 0.2F;

    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(RobotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_EMOTION =
            SynchedEntityData.defineId(RobotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SLEEPING =
            SynchedEntityData.defineId(RobotEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_DYE =
            SynchedEntityData.defineId(RobotEntity.class, EntityDataSerializers.INT);

    private final SimpleContainer pouch = new SimpleContainer(POUCH_SIZE);
    private final RobotPoseBlend poseBlend = new RobotPoseBlend();
    private final Map<EnumRobotAction, AnimationState> animations =
            new EnumMap<>(EnumRobotAction.class);
    private RobotWorkGoal workGoal;
    private @Nullable BlockPos homePos;
    private @Nullable BlockPos openedContainerPos;
    private int lastWorkTick = -WORK_FACE_LINGER_TICKS;
    private boolean ownerWasFar;
    private int eatTicks;
    private int happyTicks;
    private int curiousTicks;
    private EnumRobotEmotion expressed = EnumRobotEmotion.IDLE_BLINK;
    private int expressedTicks;
    private int stayTicks;

    public RobotEntity(
            final @NotNull EntityType<? extends RobotEntity> type, final @NotNull Level level) {
        super(type, level);
        this.moveControl = new RobotControls.Move(this);
        this.jumpControl = new RobotControls.Jump(this);
        this.getNavigation().setRequiredPathLength((float) FOLLOW_RANGE);
        this.getNavigation().setCanOpenDoors(true);
        this.setPersistenceRequired();
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        for (final EnumRobotAction action : EnumRobotAction.values()) {
            this.animations.put(action, new AnimationState());
        }
    }

    @Override
    protected @NotNull PathNavigation createNavigation(final @NotNull Level level) {
        return new RobotNavigation(this, level);
    }

    /**
     * The keys a journey presses this tick, or null while the game's own controls move the robot.
     */
    public @Nullable Input keys() {
        return this.getNavigation() instanceof final RobotNavigation robot ? robot.keys() : null;
    }

    @Override
    public void remove(final @NotNull RemovalReason reason) {
        if (reason.shouldDestroy() && this.getNavigation() instanceof final RobotNavigation robot) {
            robot.leave();
        }
        super.remove(reason);
    }

    // Journeys predict player movement, so a robot on one moves like a player: the rest of
    // LocalPlayer's and Player's movement rules follow.
    @Override
    public float maxUpStep() {
        return this.keys() == null ? super.maxUpStep() : PLAYER_STEP_HEIGHT;
    }

    @Override
    protected float getFlyingSpeed() {
        return this.keys() != null && this.isSprinting()
                ? PLAYER_SPRINT_AIR_SPEED
                : super.getFlyingSpeed();
    }

    @Override
    protected boolean isHorizontalCollisionMinor(final @NotNull Vec3 movement) {
        final double length = movement.horizontalDistance();
        if (this.keys() == null || this.zza == 0.0F || length * length < STILL_MOVEMENT_SQR) {
            return super.isHorizontalCollisionMinor(movement);
        }
        final double angle = Math.toRadians(this.getYRot());
        final double along = -Math.sin(angle) * movement.x + Math.cos(angle) * movement.z;
        return Math.acos(along / length) < MINOR_COLLISION_ANGLE;
    }

    @Override
    protected @NotNull Vec3 maybeBackOffFromEdge(
            final @NotNull Vec3 delta, final @NotNull MoverType type) {
        final float drop = this.maxUpStep();
        if (this.keys() == null
                || delta.y > 0.0
                || type != MoverType.SELF
                || !this.isShiftKeyDown()
                || !(this.onGround()
                        || this.fallDistance < drop
                                && !this.canFall(0.0, 0.0, drop - this.fallDistance))) {
            return delta;
        }
        double x = delta.x;
        double z = delta.z;
        while (x != 0.0 && this.canFall(x, 0.0, drop)) {
            x = towardZero(x);
        }
        while (z != 0.0 && this.canFall(0.0, z, drop)) {
            z = towardZero(z);
        }
        while (x != 0.0 && z != 0.0 && this.canFall(x, z, drop)) {
            x = towardZero(x);
            z = towardZero(z);
        }
        return new Vec3(x, delta.y, z);
    }

    private static double towardZero(final double movement) {
        return Math.abs(movement) <= EDGE_STEP ? 0.0 : movement - Math.signum(movement) * EDGE_STEP;
    }

    private boolean canFall(final double x, final double z, final double drop) {
        final AABB box = this.getBoundingBox();
        return this.level()
                .noCollision(
                        this,
                        new AABB(
                                box.minX + BOX_MARGIN + x,
                                box.minY - drop - BOX_MARGIN,
                                box.minZ + BOX_MARGIN + z,
                                box.maxX - BOX_MARGIN + x,
                                box.minY,
                                box.maxZ - BOX_MARGIN + z));
    }

    public static @NotNull AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE)
                .add(Attributes.STEP_HEIGHT, STEP_HEIGHT);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(PRIORITY_SURVIVE, new FloatGoal(this));
        this.goalSelector.addGoal(
                PRIORITY_SURVIVE,
                new TamableAnimal.TamableAnimalPanicGoal(
                        PANIC_SPEED, DamageTypeTags.PANIC_ENVIRONMENTAL_CAUSES));
        // The path finder leads through closed wooden doors.
        this.goalSelector.addGoal(PRIORITY_SURVIVE, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(PRIORITY_SIT, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(
                PRIORITY_AVOID_CREEPER,
                new AvoidEntityGoal<>(
                        this,
                        Creeper.class,
                        creeper -> creeper != this.getTarget(),
                        (float) CREEPER_AVOID_DISTANCE,
                        1.0,
                        CREEPER_AVOID_SPRINT_SPEED,
                        EntitySelector.NO_CREATIVE_OR_SPECTATOR));
        this.goalSelector.addGoal(PRIORITY_MELEE, new MeleeAttackGoal(this, MELEE_SPEED, true));
        this.workGoal = new RobotWorkGoal(this);
        this.goalSelector.addGoal(PRIORITY_WORK, this.workGoal);
        this.goalSelector.addGoal(
                PRIORITY_FOLLOW,
                new RobotFollowGoal(this, FOLLOW_SPEED, SIT_DISTANCE_START, FOLLOW_STOP_DISTANCE));
        this.goalSelector.addGoal(PRIORITY_HOME, new RobotHomeGoal(this, STROLL_SPEED));
        this.goalSelector.addGoal(
                PRIORITY_STROLL, new WaterAvoidingRandomStrollGoal(this, STROLL_SPEED));
        this.goalSelector.addGoal(
                PRIORITY_LOOK, new LookAtPlayerGoal(this, Player.class, LOOK_DISTANCE));
        this.goalSelector.addGoal(PRIORITY_LOOK, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(TARGET_PRIORITY_HURT_BY, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(TARGET_PRIORITY_GUARD, new RobotGuardTargetGoal(this));
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.@NotNull Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_MODE, EnumRobotMode.FOLLOW.ordinal());
        builder.define(DATA_EMOTION, EnumRobotEmotion.IDLE_BLINK.ordinal());
        builder.define(DATA_SLEEPING, false);
        builder.define(DATA_DYE, NO_DYE);
    }

    // ---- state
    // -----------------------------------------------------------------------------------------------

    public @NotNull EnumRobotMode getMode() {
        return EnumRobotMode.byId(this.entityData.get(DATA_MODE));
    }

    public @NotNull EnumRobotEmotion getEmotion() {
        return EnumRobotEmotion.byId(this.entityData.get(DATA_EMOTION));
    }

    public boolean isRobotSleeping() {
        return this.entityData.get(DATA_SLEEPING);
    }

    public boolean isWorking() {
        return this.getMode() == EnumRobotMode.WORK;
    }

    /** The accent colour that tints the antenna bulb and chest heart, or null when undyed. */
    public @Nullable DyeColor getDye() {
        final int id = this.entityData.get(DATA_DYE);
        return id == NO_DYE ? null : DyeColor.byId(id);
    }

    public void setDye(final @Nullable DyeColor dye) {
        this.entityData.set(DATA_DYE, dye == null ? NO_DYE : dye.getId());
    }

    /** Client-side smoothing of the pose weights the model blends between. */
    public @NotNull RobotPoseBlend poseBlend() {
        return this.poseBlend;
    }

    public @Nullable BlockPos getHomePos() {
        return this.homePos;
    }

    /** Called every tick a work task runs; keeps the focused face for a moment afterwards. */
    public void markWorking() {
        this.lastWorkTick = this.tickCount;
    }

    private boolean recentlyWorked() {
        return this.tickCount - this.lastWorkTick < WORK_FACE_LINGER_TICKS;
    }

    /** Switches mode, putting the companion to work at its current position when it enters WORK. */
    public void setMode(final @NotNull EnumRobotMode mode) {
        this.applyMode(mode);
        if (mode == EnumRobotMode.WORK) {
            this.homePos = this.blockPosition();
            this.workGoal.beginShift();
        }
    }

    private void applyMode(final EnumRobotMode mode) {
        this.entityData.set(DATA_MODE, mode.ordinal());
        final boolean stay = mode == EnumRobotMode.STAY;
        this.setOrderedToSit(stay);
        this.setInSittingPose(stay);
        this.stayTicks = 0;
        this.getNavigation().stop();
        if (stay) {
            this.setTarget(null);
        }
    }

    public @NotNull AnimationState animation(final @NotNull EnumRobotAction action) {
        return this.animations.get(action);
    }

    public void triggerAction(final @NotNull EnumRobotAction action) {
        this.level().broadcastEntityEvent(this, action.eventId());
    }

    public void onAssembled() {
        this.happyTicks = HAPPY_TICKS;
        this.triggerAction(EnumRobotAction.WAVE);
    }

    @Override
    public @NotNull SimpleContainer getInventory() {
        return this.pouch;
    }

    // ---- interaction
    // -----------------------------------------------------------------------------------------

    @Override
    public @NotNull InteractionResult mobInteract(
            final @NotNull Player player, final @NotNull InteractionHand hand) {
        final ItemStack held = player.getItemInHand(hand);
        if (!this.isTame()) {
            if (held.isEmpty() && this.getOwnerReference() == null) {
                if (!this.level().isClientSide()) {
                    this.tame(player);
                    this.cheer();
                    this.level().broadcastEntityEvent(this, EntityEvent.TAMING_SUCCEEDED);
                }
                return InteractionResult.SUCCESS;
            }
            return super.mobInteract(player, hand);
        }
        if (!this.isOwnedBy(player)) {
            return super.mobInteract(player, hand);
        }
        final DyeColor dye = held.is(ItemTags.DYES) ? held.get(DataComponents.DYE) : null;
        if (dye != null && dye != this.getDye()) {
            if (!this.level().isClientSide()) {
                this.applyDye(player, held, dye);
            }
            return InteractionResult.SUCCESS;
        }
        final float healAmount = RobotHealing.amount(held.getItem());
        if (healAmount > 0.0F && this.getHealth() < this.getMaxHealth()) {
            if (!this.level().isClientSide()) {
                this.absorb(player, hand, held, healAmount);
            }
            return InteractionResult.SUCCESS;
        }
        final InteractionResult superResult = super.mobInteract(player, hand);
        if (superResult.consumesAction()) {
            return superResult;
        }
        if (hand == InteractionHand.MAIN_HAND && (held.isEmpty() || player.isShiftKeyDown())) {
            if (!this.level().isClientSide()) {
                this.cycleMode(player);
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        return superResult;
    }

    private void absorb(
            final Player player,
            final InteractionHand hand,
            final ItemStack stack,
            final float amount) {
        this.usePlayerItem(player, hand, stack);
        this.heal(amount);
        this.eatTicks = EAT_TICKS;
        this.happyTicks = HAPPY_TICKS;
        this.stayTicks = 0;
        this.triggerAction(EnumRobotAction.ABSORB);
        this.level().broadcastEntityEvent(this, (byte) EVENT_ABSORB_PARTICLES);
        this.playSound(
                ModSounds.CHIME,
                1.0F,
                CHIME_BASE_PITCH + this.random.nextFloat() * HEAL_PITCH_VARIATION);
        this.playSound(ModSounds.MUNCH, EAT_VOLUME, 1.0F);
        this.gameEvent(GameEvent.EAT);
        this.recordAction(ModStats.ORES_FED, 1, EnumRobotMilestone.FED);
    }

    private void applyDye(final Player player, final ItemStack stack, final DyeColor dye) {
        this.setDye(dye);
        stack.consume(1, player);
        this.playSound(SoundEvents.DYE_USE);
        this.happyTicks = HAPPY_TICKS;
        this.recordAction(ModStats.ROBOTS_DYED, 1, EnumRobotMilestone.DYED);
    }

    /**
     * Credits the owner, when they are online, with a statistic and a milestone for something this
     * companion just did. A companion nobody owns earns nothing.
     */
    public void recordAction(
            final @NotNull Identifier stat,
            final int amount,
            final @Nullable EnumRobotMilestone milestone) {
        if (this.getOwner() instanceof ServerPlayer owner) {
            owner.awardStat(stat, amount);
            if (milestone != null) {
                ModTriggers.MILESTONE.trigger(owner, milestone);
            }
        }
    }

    private void cycleMode(final Player player) {
        final EnumRobotMode next = this.getMode().next();
        this.setMode(next);
        this.cheer();
        final float pitch =
                switch (next) {
                    case FOLLOW -> FOLLOW_PITCH;
                    case STAY -> STAY_PITCH;
                    case WORK -> CHIME_BASE_PITCH;
                };
        this.playSound(ModSounds.CHIME, 1.0F, pitch);
        player.sendOverlayMessage(
                Component.translatable(
                        "robobuddy.message.mode", this.getDisplayName(), next.label()));
    }

    public void reportDone(final int itemsSorted, final int cropsHarvested) {
        this.cheer();
        this.playSound(ModSounds.CHIME, 1.0F, CHIME_BASE_PITCH);
        if (this.getOwner() instanceof ServerPlayer owner) {
            final MutableComponent work = Component.empty();
            if (itemsSorted > 0) {
                work.append(counted("robobuddy.message.done.items", itemsSorted));
            }
            if (itemsSorted > 0 && cropsHarvested > 0) {
                work.append(", ");
            }
            if (cropsHarvested > 0) {
                work.append(counted("robobuddy.message.done.crops", cropsHarvested));
            }
            owner.sendOverlayMessage(
                    Component.translatable("robobuddy.message.done", this.getDisplayName(), work));
        }
    }

    private static Component counted(final String key, final int count) {
        return Component.translatable(count == 1 ? key + ".one" : key, count);
    }

    private void cheer() {
        this.happyTicks = HAPPY_TICKS;
        this.triggerAction(EnumRobotAction.WAVE);
    }

    @Override
    public boolean isFood(final @NotNull ItemStack stack) {
        return false;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(
            final @NotNull ServerLevel level, final @NotNull AgeableMob partner) {
        return null;
    }

    @Override
    public boolean wantsToAttack(
            final @NotNull LivingEntity target, final @NotNull LivingEntity owner) {
        if (target instanceof Creeper) {
            return target.distanceToSqr(owner) > CREEPER_SAFE_DISTANCE_FROM_OWNER_SQR;
        }
        if (target instanceof Player victim
                && owner instanceof Player attacker
                && !attacker.canHarmPlayer(victim)) {
            return false;
        }
        return !(target instanceof TamableAnimal animal && animal.isTame());
    }

    // ---- ticking
    // ---------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel serverLevel) {
            this.serverTick(serverLevel);
        }
    }

    private void serverTick(final ServerLevel level) {
        if (this.eatTicks > 0) {
            this.eatTicks--;
        }
        if (this.happyTicks > 0) {
            this.happyTicks--;
        }
        if (this.curiousTicks > 0) {
            this.curiousTicks--;
        }
        this.syncHeldItem();
        this.updateSleep(level);
        this.greetOwner();
        if (this.curiousTicks == 0
                && !this.isWorkingOrBusy()
                && this.random.nextInt(CURIOUS_ODDS) == 0
                && level.getNearestPlayer(this, CURIOUS_RANGE) != null) {
            this.curiousTicks = CURIOUS_TICKS;
        }
        this.lowHealthEffects(level);
        this.tearEffects(level);
        final EnumRobotEmotion emotion = this.computeEmotion();
        if (emotion != this.getEmotion()) {
            this.entityData.set(DATA_EMOTION, emotion.ordinal());
        }
    }

    private boolean isWorkingOrBusy() {
        return this.recentlyWorked() || this.getTarget() != null;
    }

    private void syncHeldItem() {
        ItemStack shown = ItemStack.EMPTY;
        for (int slot = 0; slot < this.pouch.getContainerSize(); slot++) {
            final ItemStack stack = this.pouch.getItem(slot);
            if (!stack.isEmpty()) {
                shown = stack;
                break;
            }
        }
        if (!ItemStack.matches(shown, this.getItemBySlot(EquipmentSlot.MAINHAND))) {
            this.setItemSlot(EquipmentSlot.MAINHAND, shown.copy());
        }
    }

    private void updateSleep(final ServerLevel level) {
        final boolean stay = this.getMode() == EnumRobotMode.STAY;
        this.stayTicks = stay ? this.stayTicks + 1 : 0;
        final LivingEntity owner = this.getOwner();
        final boolean ownerClose = owner != null && this.distanceToSqr(owner) < WAKE_DISTANCE_SQR;
        final boolean sleepy = this.stayTicks > SLEEP_AFTER_STAY_TICKS || level.isDarkOutside();
        final boolean sleeping =
                stay && sleepy && !ownerClose && this.getTarget() == null && !this.isPassenger();
        if (sleeping != this.isRobotSleeping()) {
            this.entityData.set(DATA_SLEEPING, sleeping);
        }
        if (sleeping && this.tickCount % SLEEP_Z_INTERVAL == 0) {
            level.sendParticles(
                    ModParticles.SLEEP_Z,
                    this.getX(),
                    this.getY() + this.getBbHeight(),
                    this.getZ(),
                    1,
                    SLEEP_Z_SPREAD_XZ,
                    SLEEP_Z_SPREAD_Y,
                    SLEEP_Z_SPREAD_XZ,
                    0.0);
        }
    }

    private void greetOwner() {
        final LivingEntity owner = this.getOwner();
        if (owner == null || this.isRobotSleeping()) {
            return;
        }
        final double distance = this.distanceToSqr(owner);
        if (distance > GREET_FAR_SQR) {
            this.ownerWasFar = true;
        } else if (this.ownerWasFar && distance < GREET_NEAR_SQR) {
            this.ownerWasFar = false;
            this.cheer();
        }
    }

    private void lowHealthEffects(final ServerLevel level) {
        if (!this.isLowHealth() || this.tickCount % LOW_HEALTH_FX_INTERVAL != 0) {
            return;
        }
        level.sendParticles(
                ParticleTypes.SMOKE,
                this.getX(),
                this.getY() + this.getBbHeight() * SMOKE_HEIGHT_FRACTION,
                this.getZ(),
                PARTICLE_COUNT_SMALL,
                SMOKE_SPREAD,
                SMOKE_SPREAD,
                SMOKE_SPREAD,
                SMOKE_SPEED);
        level.sendParticles(
                ParticleTypes.ELECTRIC_SPARK,
                this.getX(),
                this.getY() + this.getBbHeight() * SPARK_HEIGHT_FRACTION,
                this.getZ(),
                PARTICLE_COUNT_SMALL,
                SPARK_SPREAD,
                SPARK_SPREAD,
                SPARK_SPREAD,
                SPARK_SPEED);
    }

    /** Tears fall from the face screen for as long as the hurt face shows. */
    private void tearEffects(final ServerLevel level) {
        if (this.expressed != EnumRobotEmotion.HURT
                || this.expressedTicks <= 0
                || this.tickCount % TEAR_INTERVAL_TICKS != 0) {
            return;
        }
        level.sendParticles(
                ParticleTypes.FALLING_WATER,
                this.getX(),
                this.getY() + this.getBbHeight() * TEAR_HEIGHT_FRACTION,
                this.getZ(),
                TEAR_COUNT,
                TEAR_SPREAD,
                0.0,
                TEAR_SPREAD,
                TEAR_SPEED);
    }

    /** A burst of sparks and smoke at the moment a companion is hurt. */
    private void hurtEffects(final ServerLevel level) {
        level.sendParticles(
                ParticleTypes.ELECTRIC_SPARK,
                this.getX(),
                this.getY() + this.getBbHeight() * SPARK_HEIGHT_FRACTION,
                this.getZ(),
                HURT_SPARK_COUNT,
                SPARK_SPREAD,
                SPARK_SPREAD,
                SPARK_SPREAD,
                SPARK_SPEED);
        level.sendParticles(
                ParticleTypes.SMOKE,
                this.getX(),
                this.getY() + this.getBbHeight() * SMOKE_HEIGHT_FRACTION,
                this.getZ(),
                HURT_SMOKE_COUNT,
                SMOKE_SPREAD,
                SMOKE_SPREAD,
                SMOKE_SPREAD,
                SMOKE_SPEED);
    }

    public boolean isLowHealth() {
        return this.getHealth() <= this.getMaxHealth() * LOW_HEALTH_FRACTION;
    }

    /** Shows {@code emotion} for {@code ticks}, whatever the companion is doing. */
    public void express(final @NotNull EnumRobotEmotion emotion, final int ticks) {
        this.expressed = emotion;
        this.expressedTicks = ticks;
    }

    private @NotNull EnumRobotEmotion computeEmotion() {
        if (this.expressedTicks > 0) {
            this.expressedTicks--;
            return this.expressed;
        }
        if (this.eatTicks > 0) {
            return EnumRobotEmotion.EATING_ORE;
        }
        if (this.getTarget() != null && this.getTarget().isAlive()) {
            return EnumRobotEmotion.COMBAT_ALERT;
        }
        if (this.isLowHealth()) {
            return EnumRobotEmotion.WORRIED_LOW_HP;
        }
        if (this.isRobotSleeping()) {
            return EnumRobotEmotion.SLEEPY;
        }
        if (this.happyTicks > 0) {
            return EnumRobotEmotion.HAPPY;
        }
        if (this.recentlyWorked()) {
            return EnumRobotEmotion.FOCUSED_WORKING;
        }
        if (this.curiousTicks > 0) {
            return EnumRobotEmotion.CURIOUS;
        }
        return EnumRobotEmotion.IDLE_BLINK;
    }

    @Override
    public boolean hurtServer(
            final @NotNull ServerLevel level,
            final @NotNull DamageSource source,
            final float damage) {
        if (this.isInvulnerableTo(level, source)) {
            return false;
        }
        final boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.isAlive()) {
            this.happyTicks = 0;
            this.express(EnumRobotEmotion.HURT, HURT_FACE_TICKS);
            this.hurtEffects(level);
            if (this.getMode() == EnumRobotMode.STAY) {
                this.setMode(EnumRobotMode.FOLLOW);
            }
        }
        return hurt;
    }

    @Override
    public boolean killedEntity(
            final @NotNull ServerLevel level,
            final @NotNull LivingEntity entity,
            final @NotNull DamageSource source) {
        if (entity instanceof Enemy) {
            this.recordAction(ModStats.MOBS_DEFEATED, 1, EnumRobotMilestone.DEFENDED);
        }
        return super.killedEntity(level, entity, source);
    }

    // ---- events (client)
    // -------------------------------------------------------------------------------------

    @Override
    public void handleEntityEvent(final byte id) {
        final EnumRobotAction action = EnumRobotAction.byEvent(id);
        if (action != null) {
            this.animations.get(action).start(this.tickCount);
        } else if (id == EVENT_ABSORB_PARTICLES) {
            for (int i = 0; i < PARTICLE_COUNT_HEAL; i++) {
                this.level()
                        .addParticle(
                                this.random.nextBoolean()
                                        ? ParticleTypes.HEART
                                        : ParticleTypes.HAPPY_VILLAGER,
                                this.getRandomX(ABSORB_PARTICLE_SPREAD),
                                this.getRandomY(),
                                this.getRandomZ(ABSORB_PARTICLE_SPREAD),
                                0.0,
                                ABSORB_PARTICLE_RISE,
                                0.0);
            }
        } else {
            super.handleEntityEvent(id);
        }
    }

    // ---- persistence
    // -----------------------------------------------------------------------------------------

    @Override
    protected void addAdditionalSaveData(final @NotNull ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Mode", this.getMode().ordinal());
        output.storeNullable("Home", BlockPos.CODEC, this.homePos);
        output.storeNullable("Dye", DyeColor.CODEC, this.getDye());
        this.writeInventoryToTag(output);
    }

    @Override
    protected void readAdditionalSaveData(final @NotNull ValueInput input) {
        super.readAdditionalSaveData(input);
        this.applyMode(EnumRobotMode.byId(input.getIntOr("Mode", EnumRobotMode.FOLLOW.ordinal())));
        this.homePos = input.read("Home", BlockPos.CODEC).orElse(null);
        this.setDye(input.read("Dye", DyeColor.CODEC).orElse(null));
        this.readInventoryFromTag(input);
    }

    // ---- death
    // -----------------------------------------------------------------------------------------------

    @Override
    protected void dropEquipment(final @NotNull ServerLevel level) {
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        super.dropEquipment(level);
        this.pouch.removeAllItems().forEach(stack -> this.spawnAtLocation(level, stack));
    }

    /** The core drops whatever the mob-loot rule says: a companion is never lost to a game rule. */
    @Override
    protected void dropAllDeathLoot(
            final @NotNull ServerLevel level, final @NotNull DamageSource source) {
        super.dropAllDeathLoot(level, source);
        final ItemStack core = new ItemStack(ModItems.DAMAGED_ROBOT_CORE);
        if (this.hasCustomName()) {
            core.set(DataComponents.CUSTOM_NAME, this.getCustomName());
        }
        core.set(ModComponents.ROBOT_MODE, this.getMode());
        core.set(ModComponents.ROBOT_DYE, this.getDye());
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && this.getOwner() instanceof ServerPlayer owner) {
            if (!owner.getInventory().add(core)) {
                owner.spawnAtLocation(level, core);
            }
        } else {
            this.spawnAtLocation(level, core);
        }
    }

    // ---- sounds
    // ----------------------------------------------------------------------------------------------

    @Override
    protected @NotNull SoundEvent getHurtSound(final @NotNull DamageSource source) {
        return ModSounds.WHIMPER;
    }

    @Override
    protected @NotNull SoundEvent getDeathSound() {
        return ModSounds.SHUT_DOWN;
    }

    @Override
    protected void playStepSound(final @NotNull BlockPos pos, final @NotNull BlockState state) {
        this.playSound(ModSounds.STEP, STEP_VOLUME, 1.0F);
    }

    // ---- container user
    // ---------------------------------------------------------------------------------------

    public void setOpenedContainerPos(final @Nullable BlockPos pos) {
        this.openedContainerPos = pos;
    }

    @Override
    public boolean hasContainerOpen(
            final @NotNull ContainerOpenersCounter container, final @NotNull BlockPos blockPos) {
        if (this.openedContainerPos == null) {
            return false;
        }
        final BlockState state = this.level().getBlockState(this.openedContainerPos);
        return this.openedContainerPos.equals(blockPos)
                || state.getBlock() instanceof ChestBlock
                        && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                        && ChestBlock.getConnectedBlockPos(this.openedContainerPos, state)
                                .equals(blockPos);
    }

    @Override
    public double getContainerInteractionRange() {
        return CONTAINER_INTERACTION_RANGE;
    }

    public void playSoundAt(final @NotNull SoundEvent sound, final float pitch) {
        this.level().playSound(null, this.blockPosition(), sound, SoundSource.NEUTRAL, 1.0F, pitch);
    }
}
