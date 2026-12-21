package io.github.brainage04.robobuddy.robot;

import io.github.brainage04.robobuddy.registry.ModComponents;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.registry.ModParticles;
import io.github.brainage04.robobuddy.robot.goal.RobotFollowGoal;
import io.github.brainage04.robobuddy.robot.goal.RobotGuardTargetGoal;
import io.github.brainage04.robobuddy.robot.goal.RobotHomeGoal;
import io.github.brainage04.robobuddy.robot.goal.RobotWorkGoal;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A tamed robot that follows its owner like a wolf and, in {@link RobotMode#WORK}, sorts chests,
 * collects items and tends crops around the spot where it was put to work.
 */
public final class RobotEntity extends TamableAnimal implements ContainerUser, InventoryCarrier {
    public static final int POUCH_SIZE = 9;
    public static final int WORK_RADIUS = 12;
    public static final int WORK_RADIUS_VERTICAL = 5;
    public static final float MAX_HEALTH = 30.0F;
    public static final double MOVEMENT_SPEED = 0.34;
    public static final int EVENT_ABSORB_PARTICLES = 126;

    private static final double ATTACK_DAMAGE = 5.0;
    private static final double ARMOR = 4.0;
    private static final double KNOCKBACK_RESISTANCE = 0.3;
    private static final double FOLLOW_RANGE = 32.0;
    private static final double STEP_HEIGHT = 1.0;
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

    private final SimpleContainer pouch = new SimpleContainer(POUCH_SIZE);
    private final Map<RobotAction, AnimationState> animations = new EnumMap<>(RobotAction.class);
    private @Nullable BlockPos homePos;
    private @Nullable BlockPos openedContainerPos;
    private int lastWorkTick = -WORK_FACE_LINGER_TICKS;
    private boolean heldItemDirty = true;
    private boolean ownerWasFar;
    private int eatTicks;
    private int happyTicks;
    private int curiousTicks;
    private int stayTicks;

    public RobotEntity(
            final @NotNull EntityType<? extends RobotEntity> type, final @NotNull Level level) {
        super(type, level);
        this.getNavigation().setRequiredPathLength((float) FOLLOW_RANGE);
        this.getNavigation().setCanOpenDoors(true);
        this.setPersistenceRequired();
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        this.pouch.addListener(container -> this.heldItemDirty = true);
        for (final RobotAction action : RobotAction.values()) {
            this.animations.put(action, new AnimationState());
        }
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
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(
                1,
                new TamableAnimal.TamableAnimalPanicGoal(
                        1.5, DamageTypeTags.PANIC_ENVIRONMENTAL_CAUSES));
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(
                3,
                new AvoidEntityGoal<>(
                        this, Creeper.class, (float) CREEPER_AVOID_DISTANCE, 1.0, 1.2));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, MELEE_SPEED, true));
        this.goalSelector.addGoal(5, new RobotWorkGoal(this));
        this.goalSelector.addGoal(
                6, new RobotFollowGoal(this, FOLLOW_SPEED, SIT_DISTANCE_START, FOLLOW_STOP_DISTANCE));
        this.goalSelector.addGoal(7, new RobotHomeGoal(this, STROLL_SPEED));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, STROLL_SPEED));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, LOOK_DISTANCE));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(4, new RobotGuardTargetGoal(this));
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.@NotNull Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_MODE, RobotMode.FOLLOW.ordinal());
        builder.define(DATA_EMOTION, RobotEmotion.IDLE_BLINK.ordinal());
        builder.define(DATA_SLEEPING, false);
    }

    // ---- state -----------------------------------------------------------------------------------------------

    public @NotNull RobotMode getMode() {
        return RobotMode.byId(this.entityData.get(DATA_MODE));
    }

    public @NotNull RobotEmotion getEmotion() {
        return RobotEmotion.byId(this.entityData.get(DATA_EMOTION));
    }

    public boolean isRobotSleeping() {
        return this.entityData.get(DATA_SLEEPING);
    }

    public boolean isWorking() {
        return this.getMode() == RobotMode.WORK;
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
    public void setMode(final @NotNull RobotMode mode) {
        this.applyMode(mode);
        if (mode == RobotMode.WORK) {
            this.homePos = this.blockPosition();
        }
    }

    private void applyMode(final RobotMode mode) {
        this.entityData.set(DATA_MODE, mode.ordinal());
        final boolean stay = mode == RobotMode.STAY;
        this.setOrderedToSit(stay);
        this.setInSittingPose(stay);
        this.stayTicks = 0;
        this.getNavigation().stop();
        if (stay) {
            this.setTarget(null);
        }
    }

    public @NotNull AnimationState animation(final @NotNull RobotAction action) {
        return this.animations.get(action);
    }

    public void triggerAction(final @NotNull RobotAction action) {
        this.level().broadcastEntityEvent(this, action.eventId());
    }

    public void onAssembled() {
        this.happyTicks = HAPPY_TICKS;
        this.triggerAction(RobotAction.WAVE);
    }

    @Override
    public @NotNull SimpleContainer getInventory() {
        return this.pouch;
    }

    // ---- interaction -----------------------------------------------------------------------------------------

    @Override
    public @NotNull InteractionResult mobInteract(
            final @NotNull Player player, final @NotNull InteractionHand hand) {
        final ItemStack held = player.getItemInHand(hand);
        if (!this.isTame()) {
            if (held.isEmpty() && this.getOwnerReference() == null) {
                if (!this.level().isClientSide()) {
                    this.tame(player);
                    this.cheer();
                    this.level().broadcastEntityEvent(this, (byte) 7);
                }
                return InteractionResult.SUCCESS;
            }
            return super.mobInteract(player, hand);
        }
        if (!this.isOwnedBy(player)) {
            return super.mobInteract(player, hand);
        }
        final float healAmount = RobotHealing.amount(held);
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
        this.triggerAction(RobotAction.ABSORB);
        this.level().broadcastEntityEvent(this, (byte) EVENT_ABSORB_PARTICLES);
        this.playSound(
                SoundEvents.AMETHYST_BLOCK_CHIME,
                1.0F,
                CHIME_BASE_PITCH + this.random.nextFloat() * HEAL_PITCH_VARIATION);
        this.playSound(SoundEvents.GENERIC_EAT.value(), 0.6F, 1.4F);
    }

    private void cycleMode(final Player player) {
        final RobotMode next = this.getMode().next();
        this.setMode(next);
        this.cheer();
        final float pitch =
                switch (next) {
                    case FOLLOW -> FOLLOW_PITCH;
                    case STAY -> STAY_PITCH;
                    case WORK -> CHIME_BASE_PITCH;
                };
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, pitch);
        player.displayClientMessage(
                Component.translatable("robobuddy.message.mode", this.getDisplayName(), next.label()),
                true);
    }

    private void cheer() {
        this.happyTicks = HAPPY_TICKS;
        this.triggerAction(RobotAction.WAVE);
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
    public boolean wantsToAttack(final @NotNull LivingEntity target, final @NotNull LivingEntity owner) {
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

    // ---- ticking ---------------------------------------------------------------------------------------------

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
        if (this.heldItemDirty) {
            this.syncHeldItem();
        }
        this.updateSleep(level);
        this.greetOwner();
        if (this.curiousTicks == 0
                && !this.isWorkingOrBusy()
                && this.random.nextInt(CURIOUS_ODDS) == 0
                && level.getNearestPlayer(this, CURIOUS_RANGE) != null) {
            this.curiousTicks = CURIOUS_TICKS;
        }
        this.lowHealthEffects(level);
        final RobotEmotion emotion = this.computeEmotion();
        if (emotion != this.getEmotion()) {
            this.entityData.set(DATA_EMOTION, emotion.ordinal());
        }
    }

    private boolean isWorkingOrBusy() {
        return this.recentlyWorked() || this.getTarget() != null;
    }

    private void syncHeldItem() {
        this.heldItemDirty = false;
        ItemStack shown = ItemStack.EMPTY;
        for (int slot = 0; slot < this.pouch.getContainerSize(); slot++) {
            final ItemStack stack = this.pouch.getItem(slot);
            if (!stack.isEmpty()) {
                shown = stack.copy();
                break;
            }
        }
        this.setItemSlot(EquipmentSlot.MAINHAND, shown);
    }

    private void updateSleep(final ServerLevel level) {
        final boolean stay = this.getMode() == RobotMode.STAY;
        this.stayTicks = stay ? this.stayTicks + 1 : 0;
        final LivingEntity owner = this.getOwner();
        final boolean ownerClose =
                owner != null && this.distanceToSqr(owner) < WAKE_DISTANCE_SQR;
        final boolean sleepy = this.stayTicks > SLEEP_AFTER_STAY_TICKS || level.isDarkOutside();
        final boolean sleeping = stay && sleepy && !ownerClose && this.getTarget() == null;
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
                    0.15,
                    0.1,
                    0.15,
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
                this.getY() + this.getBbHeight() * 0.7,
                this.getZ(),
                PARTICLE_COUNT_SMALL,
                0.15,
                0.15,
                0.15,
                0.01);
        level.sendParticles(
                ParticleTypes.ELECTRIC_SPARK,
                this.getX(),
                this.getY() + this.getBbHeight() * 0.6,
                this.getZ(),
                PARTICLE_COUNT_SMALL,
                0.2,
                0.2,
                0.2,
                0.1);
    }

    public boolean isLowHealth() {
        return this.getHealth() <= this.getMaxHealth() * LOW_HEALTH_FRACTION;
    }

    private @NotNull RobotEmotion computeEmotion() {
        if (this.eatTicks > 0) {
            return RobotEmotion.EATING_ORE;
        }
        if (this.getTarget() != null && this.getTarget().isAlive()) {
            return RobotEmotion.COMBAT_ALERT;
        }
        if (this.isLowHealth()) {
            return RobotEmotion.WORRIED_LOW_HP;
        }
        if (this.isRobotSleeping()) {
            return RobotEmotion.SLEEPY;
        }
        if (this.happyTicks > 0) {
            return RobotEmotion.HAPPY;
        }
        if (this.recentlyWorked()) {
            return RobotEmotion.FOCUSED_WORKING;
        }
        if (this.curiousTicks > 0) {
            return RobotEmotion.CURIOUS;
        }
        return RobotEmotion.IDLE_BLINK;
    }

    @Override
    public boolean hurtServer(
            final @NotNull ServerLevel level,
            final @NotNull DamageSource source,
            final float damage) {
        if (this.isInvulnerableTo(level, source)) {
            return false;
        }
        if (this.getMode() == RobotMode.STAY) {
            this.setMode(RobotMode.FOLLOW);
        }
        return super.hurtServer(level, source, damage);
    }

    // ---- events (client) -------------------------------------------------------------------------------------

    @Override
    public void handleEntityEvent(final byte id) {
        final RobotAction action = RobotAction.byEvent(id);
        if (action != null) {
            this.animations.get(action).start(this.tickCount);
        } else if (id == EVENT_ABSORB_PARTICLES) {
            for (int i = 0; i < PARTICLE_COUNT_HEAL; i++) {
                this.level()
                        .addParticle(
                                this.random.nextBoolean()
                                        ? ParticleTypes.HEART
                                        : ParticleTypes.HAPPY_VILLAGER,
                                this.getRandomX(0.6),
                                this.getRandomY(),
                                this.getRandomZ(0.6),
                                0.0,
                                0.05,
                                0.0);
            }
        } else {
            super.handleEntityEvent(id);
        }
    }

    // ---- persistence -----------------------------------------------------------------------------------------

    @Override
    protected void addAdditionalSaveData(final @NotNull ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Mode", this.getMode().ordinal());
        output.storeNullable("Home", BlockPos.CODEC, this.homePos);
        this.writeInventoryToTag(output);
    }

    @Override
    protected void readAdditionalSaveData(final @NotNull ValueInput input) {
        super.readAdditionalSaveData(input);
        this.applyMode(RobotMode.byId(input.getIntOr("Mode", RobotMode.FOLLOW.ordinal())));
        this.homePos = input.read("Home", BlockPos.CODEC).orElse(null);
        this.readInventoryFromTag(input);
        this.heldItemDirty = true;
    }

    // ---- death -----------------------------------------------------------------------------------------------

    @Override
    protected void dropEquipment(final @NotNull ServerLevel level) {
        super.dropEquipment(level);
        this.pouch.removeAllItems().forEach(stack -> this.spawnAtLocation(level, stack));
    }

    @Override
    protected void dropCustomDeathLoot(
            final @NotNull ServerLevel level,
            final @NotNull DamageSource source,
            final boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        final ItemStack core = new ItemStack(ModItems.DAMAGED_ROBOT_CORE);
        if (this.hasCustomName()) {
            core.set(DataComponents.CUSTOM_NAME, this.getCustomName());
        }
        core.set(ModComponents.ROBOT_MODE, this.getMode());
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && this.getOwner() instanceof ServerPlayer owner) {
            owner.getInventory().placeItemBackInInventory(core);
        } else {
            this.spawnAtLocation(level, core);
        }
    }

    // ---- sounds ----------------------------------------------------------------------------------------------

    @Override
    protected @NotNull SoundEvent getHurtSound(final @NotNull DamageSource source) {
        return SoundEvents.COPPER_GOLEM_HURT;
    }

    @Override
    protected @NotNull SoundEvent getDeathSound() {
        return SoundEvents.COPPER_GOLEM_DEATH;
    }

    @Override
    protected void playStepSound(final @NotNull BlockPos pos, final @NotNull BlockState state) {
        this.playSound(SoundEvents.COPPER_GOLEM_STEP, 0.6F, 1.0F);
    }

    // ---- container user ---------------------------------------------------------------------------------------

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
