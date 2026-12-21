package io.github.brainage04.robobuddy.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.robobuddy.client.renderer.RobotRenderState;
import io.github.brainage04.robobuddy.robot.RobotAction;
import io.github.brainage04.robobuddy.robot.RobotEmotion;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.jetbrains.annotations.NotNull;

/**
 * The AutoSleep v5 robot: a boxy chassis, a heart screen on the chest, a face screen on the head,
 * teal ears and a glowing antenna bulb. All sizes are the v4/v5 sizes in texture pixels, shown at
 * {@link #MODEL_SCALE} in game. The texture layout is shared with {@code tools/generate_assets.py}.
 *
 * <p>One part tree serves four render passes ({@link Layer}), so every pass poses identically: the
 * body pass draws the chassis, and the glow passes draw the face screen, the chest heart and the
 * antenna bulb from the emissive texture.
 */
public final class RobotModel extends EntityModel<RobotRenderState>
        implements ArmedModel<RobotRenderState>, HeadedModel {
    public static final int TEXTURE_SIZE = 64;
    public static final float MODEL_SCALE = 0.75F;

    /** Which cubes a model instance draws. */
    public enum Layer {
        BODY,
        FACE,
        HEART,
        BULB
    }

    private static final float DEG = (float) (Math.PI / 180.0);
    private static final float QUARTER_TURN = (float) (Math.PI / 2.0);
    private static final float QUAD_OFFSET = 0.06F;
    private static final float BULB_GLOW_GROW = 0.03F;
    private static final float FACE_CELL_WIDTH = 9.0F;
    private static final float FACE_CELL_HEIGHT = 6.0F;

    // texture layout (texOffs), see tools/generate_assets.py
    private static final int[] TORSO_UV = {0, 0};
    private static final int[] HEAD_UV = {0, 16};
    private static final int[] ARM_UV = {0, 33};
    private static final int[] LEG_UV = {13, 33};
    private static final int[] EAR_UV = {26, 33};
    private static final int[] STALK_UV = {39, 33};
    private static final int[] BULB_UV = {0, 45};
    private static final int[] HEART_UV = {0, 0};
    private static final int[] HEART_LOW_UV = {8, 0};

    private static final float LEG_HIP_Y = -6.0F;
    private static final float LEG_X = 2.5F;
    private static final float TORSO_TOP_Y = -10.0F;
    private static final float SHOULDER_Y = -9.0F;
    private static final float SHOULDER_X = 6.0F;
    private static final float HEAD_TOP_Y = -8.0F;
    private static final float EAR_X = 6.5F;
    private static final float EAR_Y = -4.0F;
    private static final float STALK_LENGTH = 3.0F;
    private static final float ARM_REST_SWAY = 0.05F;

    // animation tuning
    private static final float WALK_FREQUENCY = 0.6662F;
    private static final float LEG_SWING = 1.1F;
    private static final float ARM_SWING = 0.9F;
    private static final float WALK_BOB = 0.8F;
    private static final float CARRY_ARM_PITCH = -1.3F;
    private static final float CARRY_ARM_SPREAD = 0.12F;
    private static final float IDLE_CYCLE_TICKS = 420.0F;
    private static final float TILT_START = 20.0F;
    private static final float TILT_END = 90.0F;
    private static final float LOOK_START = 160.0F;
    private static final float LOOK_END = 260.0F;
    private static final float STRETCH_START = 320.0F;
    private static final float STRETCH_END = 380.0F;
    private static final float SITTING_DROP = 4.5F;
    private static final float SLEEPING_LIFT = -4.0F;
    private static final float SLEEPING_SHIFT = 12.0F;
    private static final float SLEEP_BREATH_AMPLITUDE = 0.35F;
    private static final float SLEEP_BREATH_SPEED = 0.07F;
    private static final int BLINK_PERIOD_TICKS = 80;
    private static final int BLINK_LENGTH_TICKS = 4;
    private static final int BLINK_PHASE_STRIDE = 17;

    private final ModelPart rig;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart antenna;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart heart;
    private final ModelPart heartLow;
    private final Map<String, ModelPart> faces = new LinkedHashMap<>();
    private final Layer layer;

    public RobotModel(final @NotNull ModelPart root, final @NotNull Layer layer) {
        super(root);
        this.layer = layer;
        this.rig = root.getChild("rig");
        this.rightLeg = this.rig.getChild("right_leg");
        this.leftLeg = this.rig.getChild("left_leg");
        this.body = this.rig.getChild("body");
        this.head = this.body.getChild("head");
        this.antenna = this.head.getChild("antenna");
        this.rightArm = this.body.getChild("right_arm");
        this.leftArm = this.body.getChild("left_arm");
        this.heart = this.body.getChild("heart");
        this.heartLow = this.body.getChild("heart_low");
        for (final RobotEmotion emotion : RobotEmotion.values()) {
            for (final String name : facePartNames(emotion)) {
                this.faces.put(name, this.head.getChild("face_" + name));
            }
        }
    }

    private static String[] facePartNames(final RobotEmotion emotion) {
        return emotion == RobotEmotion.IDLE_BLINK
                ? new String[] {"idle", "idle_blink"}
                : new String[] {emotion.texturePart()};
    }

    private static final Map<String, int[]> FACE_CELLS =
            Map.ofEntries(
                    Map.entry("happy", new int[] {0, 8}),
                    Map.entry("curious", new int[] {10, 8}),
                    Map.entry("focused_working", new int[] {20, 8}),
                    Map.entry("combat_alert", new int[] {30, 8}),
                    Map.entry("worried_low_hp", new int[] {40, 8}),
                    Map.entry("sleepy", new int[] {0, 15}),
                    Map.entry("eating_ore", new int[] {10, 15}),
                    Map.entry("idle", new int[] {20, 15}),
                    Map.entry("idle_blink", new int[] {30, 15}));

    /** The face cells of {@code robot_glow.png} as {part name, {u, v}}. */
    public static @NotNull Map<String, int[]> faceCells() {
        return FACE_CELLS;
    }

    public static @NotNull LayerDefinition createLayer(final @NotNull Layer layer) {
        final MeshDefinition mesh = new MeshDefinition();
        final PartDefinition rig =
                mesh.getRoot()
                        .addOrReplaceChild(
                                "rig",
                                CubeListBuilder.create(),
                                PartPose.offset(0.0F, 24.0F, 0.0F));
        buildRig(rig, layer);
        return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    private static void buildRig(final PartDefinition rig, final Layer layer) {
        final boolean body = layer == Layer.BODY;
        final CubeListBuilder leg =
                body
                        ? CubeListBuilder.create()
                                .texOffs(LEG_UV[0], LEG_UV[1])
                                .addBox(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F)
                        : CubeListBuilder.create();
        rig.addOrReplaceChild("right_leg", leg, PartPose.offset(-LEG_X, LEG_HIP_Y, 0.0F));
        rig.addOrReplaceChild(
                "left_leg",
                body
                        ? CubeListBuilder.create()
                                .mirror()
                                .texOffs(LEG_UV[0], LEG_UV[1])
                                .addBox(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F)
                        : CubeListBuilder.create(),
                PartPose.offset(LEG_X, LEG_HIP_Y, 0.0F));

        final PartDefinition torso =
                rig.addOrReplaceChild(
                        "body",
                        body
                                ? CubeListBuilder.create()
                                        .texOffs(TORSO_UV[0], TORSO_UV[1])
                                        .addBox(-4.5F, -10.0F, -2.5F, 9.0F, 10.0F, 5.0F)
                                : CubeListBuilder.create(),
                        PartPose.offset(0.0F, LEG_HIP_Y, 0.0F));
        final Set<Direction> front = Set.of(Direction.NORTH);
        torso.addOrReplaceChild(
                "heart",
                layer == Layer.HEART
                        ? CubeListBuilder.create()
                                .texOffs(HEART_UV[0], HEART_UV[1])
                                .addBox(-3.5F, -8.0F, -2.5F - QUAD_OFFSET, 7.0F, 6.0F, 0.0F, front)
                        : CubeListBuilder.create(),
                PartPose.ZERO);
        torso.addOrReplaceChild(
                "heart_low",
                layer == Layer.HEART
                        ? CubeListBuilder.create()
                                .texOffs(HEART_LOW_UV[0], HEART_LOW_UV[1])
                                .addBox(-3.5F, -8.0F, -2.5F - QUAD_OFFSET, 7.0F, 6.0F, 0.0F, front)
                        : CubeListBuilder.create(),
                PartPose.ZERO);

        final PartDefinition head =
                torso.addOrReplaceChild(
                        "head",
                        body
                                ? CubeListBuilder.create()
                                        .texOffs(HEAD_UV[0], HEAD_UV[1])
                                        .addBox(-5.5F, -8.0F, -4.0F, 11.0F, 8.0F, 8.0F)
                                : CubeListBuilder.create(),
                        PartPose.offset(0.0F, TORSO_TOP_Y, 0.0F));
        head.addOrReplaceChild(
                "ear_right",
                body
                        ? CubeListBuilder.create()
                                .texOffs(EAR_UV[0], EAR_UV[1])
                                .addBox(-1.0F, -2.0F, -2.0F, 2.0F, 4.0F, 4.0F)
                        : CubeListBuilder.create(),
                PartPose.offset(-EAR_X, EAR_Y, 0.0F));
        head.addOrReplaceChild(
                "ear_left",
                body
                        ? CubeListBuilder.create()
                                .mirror()
                                .texOffs(EAR_UV[0], EAR_UV[1])
                                .addBox(-1.0F, -2.0F, -2.0F, 2.0F, 4.0F, 4.0F)
                        : CubeListBuilder.create(),
                PartPose.offset(EAR_X, EAR_Y, 0.0F));
        final PartDefinition antenna =
                head.addOrReplaceChild(
                        "antenna",
                        CubeListBuilder.create(),
                        PartPose.offset(0.0F, HEAD_TOP_Y, 0.0F));
        antenna.addOrReplaceChild(
                "stalk",
                body
                        ? CubeListBuilder.create()
                                .texOffs(STALK_UV[0], STALK_UV[1])
                                .addBox(-0.5F, -STALK_LENGTH, -0.5F, 1.0F, STALK_LENGTH, 1.0F)
                        : CubeListBuilder.create(),
                PartPose.ZERO);
        final CubeListBuilder bulb;
        if (layer == Layer.BODY) {
            bulb =
                    CubeListBuilder.create()
                            .texOffs(BULB_UV[0], BULB_UV[1])
                            .addBox(-2.0F, -4.0F, -2.0F, 4.0F, 4.0F, 4.0F);
        } else if (layer == Layer.BULB) {
            bulb =
                    CubeListBuilder.create()
                            .texOffs(BULB_UV[0], BULB_UV[1])
                            .addBox(
                                    -2.0F,
                                    -4.0F,
                                    -2.0F,
                                    4.0F,
                                    4.0F,
                                    4.0F,
                                    new CubeDeformation(BULB_GLOW_GROW));
        } else {
            bulb = CubeListBuilder.create();
        }
        antenna.addOrReplaceChild("bulb", bulb, PartPose.offset(0.0F, -STALK_LENGTH, 0.0F));
        for (final Map.Entry<String, int[]> cell : faceCells().entrySet()) {
            head.addOrReplaceChild(
                    "face_" + cell.getKey(),
                    layer == Layer.FACE
                            ? CubeListBuilder.create()
                                    .texOffs(cell.getValue()[0], cell.getValue()[1])
                                    .addBox(
                                            -FACE_CELL_WIDTH / 2.0F,
                                            -7.0F,
                                            -4.0F - QUAD_OFFSET,
                                            FACE_CELL_WIDTH,
                                            FACE_CELL_HEIGHT,
                                            0.0F,
                                            front)
                            : CubeListBuilder.create(),
                    PartPose.ZERO);
        }

        torso.addOrReplaceChild(
                "right_arm",
                body
                        ? CubeListBuilder.create()
                                .texOffs(ARM_UV[0], ARM_UV[1])
                                .addBox(-1.5F, 0.0F, -1.5F, 3.0F, 8.0F, 3.0F)
                        : CubeListBuilder.create(),
                PartPose.offset(-SHOULDER_X, SHOULDER_Y, 0.0F));
        torso.addOrReplaceChild(
                "left_arm",
                body
                        ? CubeListBuilder.create()
                                .mirror()
                                .texOffs(ARM_UV[0], ARM_UV[1])
                                .addBox(-1.5F, 0.0F, -1.5F, 3.0F, 8.0F, 3.0F)
                        : CubeListBuilder.create(),
                PartPose.offset(SHOULDER_X, SHOULDER_Y, 0.0F));
    }

    public @NotNull Layer layer() {
        return this.layer;
    }

    @Override
    public @NotNull ModelPart getHead() {
        return this.head;
    }

    @Override
    public void translateToHand(
            final @NotNull RobotRenderState state,
            final @NotNull HumanoidArm arm,
            final @NotNull PoseStack poseStack) {
        this.root.translateAndRotate(poseStack);
        this.rig.translateAndRotate(poseStack);
        this.body.translateAndRotate(poseStack);
        (arm == HumanoidArm.RIGHT ? this.rightArm : this.leftArm).translateAndRotate(poseStack);
        poseStack.translate(0.0F, -2.0F / 16.0F, 0.0F);
    }

    // ---- animation
    // -------------------------------------------------------------------------------------------

    @Override
    public void setupAnim(final @NotNull RobotRenderState state) {
        super.setupAnim(state);
        final float t = state.ageInTicks;
        this.showFace(state);
        this.heart.visible = !state.lowHealth;
        this.heartLow.visible = state.lowHealth;
        if (state.sleeping) {
            this.poseSleeping(state, t);
        } else if (state.sitting) {
            this.poseSitting(state, t);
        } else {
            this.poseStanding(state, t);
        }
        this.animateAntenna(state, t);
        this.applyActions(state, t);
        this.applyHurtAndAttack(state);
    }

    private void showFace(final RobotRenderState state) {
        String shown = state.emotion.texturePart();
        if (state.emotion == RobotEmotion.IDLE_BLINK) {
            shown = isBlinking(state) ? "idle_blink" : "idle";
        }
        for (final Map.Entry<String, ModelPart> face : this.faces.entrySet()) {
            face.getValue().visible = face.getKey().equals(shown);
        }
    }

    private static boolean isBlinking(final RobotRenderState state) {
        final int tick = (int) state.ageInTicks + state.idlePhase * BLINK_PHASE_STRIDE;
        return Math.floorMod(tick, BLINK_PERIOD_TICKS) < BLINK_LENGTH_TICKS;
    }

    private void poseStanding(final RobotRenderState state, final float t) {
        final float walk = state.walkAnimationPos * WALK_FREQUENCY;
        final float speed = Math.min(state.walkAnimationSpeed, 1.0F);
        this.rightLeg.xRot = Mth.cos(walk) * LEG_SWING * speed;
        this.leftLeg.xRot = Mth.cos(walk + Mth.PI) * LEG_SWING * speed;
        this.rig.y -= Math.abs(Mth.sin(walk)) * WALK_BOB * speed;
        this.head.xRot = state.xRot * DEG;
        this.head.yRot = state.yRot * DEG;

        if (state.carrying) {
            final float bob = Mth.sin(t * 0.2F) * 0.04F;
            this.rightArm.xRot = CARRY_ARM_PITCH + bob;
            this.leftArm.xRot = CARRY_ARM_PITCH - bob;
            this.rightArm.zRot = -CARRY_ARM_SPREAD;
            this.leftArm.zRot = CARRY_ARM_SPREAD;
        } else {
            this.rightArm.xRot = Mth.cos(walk + Mth.PI) * ARM_SWING * speed;
            this.leftArm.xRot = Mth.cos(walk) * ARM_SWING * speed;
            this.rightArm.zRot = ARM_REST_SWAY + Mth.sin(t * 0.07F) * 0.03F;
            this.leftArm.zRot = -ARM_REST_SWAY - Mth.sin(t * 0.07F + 1.0F) * 0.03F;
        }

        switch (state.emotion) {
            case HAPPY -> {
                this.rig.y -= Math.abs(Mth.sin(t * 0.45F)) * 1.2F;
                this.head.zRot += Mth.sin(t * 0.3F) * 0.08F;
            }
            case CURIOUS -> {
                this.head.zRot += 0.4F;
                this.body.xRot += 0.12F;
                this.head.yRot += Mth.sin(t * 0.05F) * 0.3F;
            }
            case FOCUSED_WORKING -> {
                this.head.xRot += 0.25F;
                if (!state.carrying && speed < 0.1F) {
                    this.rightArm.xRot = -0.5F + Mth.sin(t * 0.7F) * 0.15F;
                    this.leftArm.xRot = -0.5F + Mth.sin(t * 0.7F + Mth.PI) * 0.15F;
                }
            }
            case COMBAT_ALERT -> {
                this.body.xRot += 0.2F;
                this.head.xRot += 0.1F;
                if (state.swingAnimation <= 0.0F) {
                    this.rightArm.xRot = -0.7F + Mth.sin(t * 0.5F) * 0.06F;
                    this.leftArm.xRot = -0.6F;
                }
                this.rightLeg.xRot -= 0.25F;
                this.leftLeg.xRot += 0.25F;
            }
            case WORRIED_LOW_HP -> {
                this.head.xRot += 0.25F;
                this.body.zRot += Mth.sin(t * 1.7F) * 0.03F;
                this.rightArm.zRot += 0.25F;
                this.leftArm.zRot -= 0.25F;
            }
            default -> this.idleVariety(state, t, speed);
        }
    }

    /** Three idle animations that take turns: a curious head tilt, a look around and a stretch. */
    private void idleVariety(final RobotRenderState state, final float t, final float speed) {
        if (speed > 0.05F || state.carrying) {
            return;
        }
        final float phase =
                Math.floorMod((int) t + state.idlePhase * 53, (int) IDLE_CYCLE_TICKS) + (t % 1.0F);
        if (phase >= TILT_START && phase < TILT_END) {
            final float p = (phase - TILT_START) / (TILT_END - TILT_START);
            this.head.zRot += Mth.sin(p * Mth.PI) * 0.4F;
            this.head.xRot += Mth.sin(p * Mth.PI) * 0.1F;
        } else if (phase >= LOOK_START && phase < LOOK_END) {
            final float p = (phase - LOOK_START) / (LOOK_END - LOOK_START);
            this.head.yRot += Mth.sin(p * Mth.TWO_PI) * 0.8F * Mth.sin(p * Mth.PI);
        } else if (phase >= STRETCH_START && phase < STRETCH_END) {
            final float p = (phase - STRETCH_START) / (STRETCH_END - STRETCH_START);
            final float w = Mth.sin(p * Mth.PI);
            this.rightArm.xRot = -2.7F * w;
            this.leftArm.xRot = -2.7F * w;
            this.body.xRot -= 0.12F * w;
            this.head.xRot -= 0.2F * w;
        }
    }

    private void poseSitting(final RobotRenderState state, final float t) {
        this.rig.y += SITTING_DROP;
        this.rightLeg.xRot = -QUARTER_TURN;
        this.leftLeg.xRot = -QUARTER_TURN;
        this.rightLeg.yRot = -0.15F;
        this.leftLeg.yRot = 0.15F;
        this.rightArm.xRot = -0.9F;
        this.leftArm.xRot = -0.9F;
        this.rightArm.zRot = 0.1F;
        this.leftArm.zRot = -0.1F;
        this.body.xRot = 0.1F;
        this.head.xRot = state.xRot * DEG * 0.5F + 0.15F;
        this.head.yRot = state.yRot * DEG * 0.5F;
    }

    /** Powered down on its back, head turned to one side, arms resting by its sides. */
    private void poseSleeping(final RobotRenderState state, final float t) {
        this.rig.xRot = -QUARTER_TURN;
        this.rig.z -= SLEEPING_SHIFT;
        this.rig.y += SLEEPING_LIFT + Mth.sin(t * SLEEP_BREATH_SPEED) * SLEEP_BREATH_AMPLITUDE;
        this.rightLeg.xRot = 0.0F;
        this.leftLeg.xRot = 0.05F;
        this.rightArm.zRot = 0.15F;
        this.leftArm.zRot = -0.15F;
        this.head.yRot = 0.5F;
        this.head.xRot = 0.1F;
    }

    private void animateAntenna(final RobotRenderState state, final float t) {
        final float walk = Math.min(state.walkAnimationSpeed, 1.0F);
        this.antenna.xRot +=
                Mth.sin(t * 0.12F) * 0.06F + Mth.sin(state.walkAnimationPos * 1.3F) * 0.12F * walk;
        this.antenna.zRot += Mth.cos(t * 0.09F) * 0.07F;
        if (state.emotion == RobotEmotion.HAPPY) {
            this.antenna.zRot += Mth.sin(t * 0.8F) * 0.2F;
        }
        if (state.sleeping) {
            this.antenna.xRot = 0.5F;
        }
    }

    private void applyActions(final RobotRenderState state, final float t) {
        final float reach =
                Math.max(
                        state.actionProgress(RobotAction.REACH_CHEST),
                        state.actionProgress(RobotAction.DEPOSIT));
        if (reach >= 0.0F) {
            final float w = Mth.sin(reach * Mth.PI);
            final boolean deposit = state.actionProgress(RobotAction.DEPOSIT) >= 0.0F;
            final float pitch =
                    deposit ? -1.2F * w - 0.4F * Mth.sin(reach * Mth.TWO_PI) : -1.5F * w;
            this.rightArm.xRot = Mth.lerp(w, this.rightArm.xRot, pitch);
            this.leftArm.xRot = Mth.lerp(w, this.leftArm.xRot, pitch);
            this.body.xRot += 0.25F * w;
            this.head.xRot += 0.2F * w;
        }
        final float absorb = state.actionProgress(RobotAction.ABSORB);
        if (absorb >= 0.0F) {
            final float fade = 1.0F - absorb;
            final float w = Mth.sin(absorb * Mth.PI);
            this.rig.y -= Math.abs(Mth.sin(absorb * Mth.PI * 3.0F)) * 2.0F * fade;
            this.rightArm.xRot = Mth.lerp(w, this.rightArm.xRot, -0.9F);
            this.leftArm.xRot = Mth.lerp(w, this.leftArm.xRot, -0.9F);
            this.rightArm.zRot -= 0.7F * w;
            this.leftArm.zRot += 0.7F * w;
            this.head.xRot += 0.3F * Mth.sin(absorb * Mth.PI * 6.0F) * fade;
        }
        final float harvest = state.actionProgress(RobotAction.HARVEST);
        if (harvest >= 0.0F) {
            final float w = Mth.sin(harvest * Mth.PI);
            this.body.xRot += 0.7F * w;
            this.head.xRot -= 0.3F * w;
            this.rightArm.xRot = -0.5F - 1.2F * Mth.sin(harvest * Mth.TWO_PI);
        }
        final float press = state.actionProgress(RobotAction.PRESS);
        if (press >= 0.0F) {
            final float w = Mth.sin(press * Mth.PI);
            this.rightArm.xRot = Mth.lerp(w, this.rightArm.xRot, -1.55F);
            this.body.yRot -= 0.2F * w;
        }
        final float wave = state.actionProgress(RobotAction.WAVE);
        if (wave >= 0.0F && !state.sleeping) {
            final float ease = Math.min(1.0F, Math.min(wave * 5.0F, (1.0F - wave) * 5.0F));
            this.rightArm.xRot = Mth.lerp(ease, this.rightArm.xRot, 0.0F);
            this.rightArm.zRot =
                    Mth.lerp(ease, this.rightArm.zRot, 2.6F + Mth.sin(t * 0.9F) * 0.35F);
            this.rig.y -= Math.abs(Mth.sin(wave * Mth.PI * 3.0F)) * 1.2F;
        }
    }

    private void applyHurtAndAttack(final RobotRenderState state) {
        if (state.hurt > 0.0F) {
            this.body.xRot -= 0.35F * state.hurt;
            this.head.xRot -= 0.3F * state.hurt;
            this.body.zRot += Mth.sin(state.ageInTicks * 2.5F) * 0.08F * state.hurt;
            this.rightArm.xRot -= 0.5F * state.hurt;
            this.leftArm.xRot -= 0.5F * state.hurt;
        }
        if (state.swingAnimation > 0.0F) {
            final float w = Mth.sin(state.swingAnimation * Mth.PI);
            this.body.xRot += 0.5F * w;
            this.rightArm.xRot = -2.0F * w;
            this.leftArm.xRot = -0.6F * w;
            this.rig.z -= 2.0F * w;
        }
    }
}
