package io.github.brainage04.robobuddy.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.robobuddy.client.renderer.RobotRenderState;
import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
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
 * <p>One part tree serves five render passes ({@link EnumLayer}), so every pass poses identically:
 * the body pass draws the chassis, and the glow passes draw the face screen, the chest heart and
 * the antenna bulb from the emissive texture.
 */
public final class RobotModel extends EntityModel<RobotRenderState>
        implements ArmedModel<RobotRenderState>, HeadedModel {
    public static final int TEXTURE_SIZE = 64;
    public static final float MODEL_SCALE = 0.75F;

    /** Which cubes a model instance draws. */
    public enum EnumLayer {
        BODY,
        FACE,
        HEART,
        HEART_SHINE,
        BULB
    }

    private record BoxSpec(float x, float y, float z, float width, float height, float depth) {}

    private record Uv(int u, int v) {}

    /** Additive offsets an emotion puts on the standing pose. */
    private record Pose(
            float bodyPitch, float headPitch, float headRoll, float armSpread, float legStride) {}

    /** A span of the idle cycle in ticks. */
    private record Window(float start, float end) {
        boolean contains(final float phase) {
            return phase >= this.start && phase < this.end;
        }

        float progress(final float phase) {
            return (phase - this.start) / (this.end - this.start);
        }
    }

    // ---- geometry (texture pixels)
    // ---------------------------------------------------------------------------

    private static final BoxSpec TORSO_BOX = new BoxSpec(-4.5F, -10.0F, -2.5F, 9.0F, 10.0F, 5.0F);
    private static final BoxSpec HEAD_BOX = new BoxSpec(-5.5F, -8.0F, -4.0F, 11.0F, 8.0F, 8.0F);
    private static final BoxSpec EAR_BOX = new BoxSpec(-1.0F, -2.0F, -2.0F, 2.0F, 4.0F, 4.0F);
    private static final BoxSpec ARM_BOX = new BoxSpec(-1.5F, 0.0F, -1.5F, 3.0F, 8.0F, 3.0F);
    private static final BoxSpec LEG_BOX = new BoxSpec(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F);
    private static final BoxSpec STALK_BOX = new BoxSpec(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F);
    private static final BoxSpec BULB_BOX = new BoxSpec(-2.0F, -4.0F, -2.0F, 4.0F, 4.0F, 4.0F);
    private static final BoxSpec HEART_QUAD = new BoxSpec(-3.5F, -8.0F, -2.56F, 7.0F, 6.0F, 0.0F);
    private static final BoxSpec FACE_QUAD = new BoxSpec(-4.5F, -7.0F, -4.06F, 9.0F, 6.0F, 0.0F);
    private static final float BULB_GLOW_GROW = 0.03F;

    // texture layout (texOffs), see tools/generate_assets.py
    private static final Uv TORSO_UV = new Uv(0, 0);
    private static final Uv HEAD_UV = new Uv(0, 16);
    private static final Uv ARM_UV = new Uv(0, 33);
    private static final Uv LEG_UV = new Uv(13, 33);
    private static final Uv EAR_UV = new Uv(26, 33);
    private static final Uv STALK_UV = new Uv(39, 33);
    private static final Uv BULB_UV = new Uv(0, 45);
    private static final Uv HEART_UV = new Uv(0, 0);
    private static final Uv HEART_LOW_UV = new Uv(8, 0);
    private static final Uv DYED_HEART_UV = new Uv(16, 0);
    private static final Uv DYED_HEART_LOW_UV = new Uv(24, 0);
    private static final Uv DYED_HEART_SHINE_UV = new Uv(32, 0);
    private static final Map<String, Uv> FACE_CELLS =
            Map.ofEntries(
                    Map.entry("happy", new Uv(0, 8)),
                    Map.entry("curious", new Uv(10, 8)),
                    Map.entry("focused_working", new Uv(20, 8)),
                    Map.entry("combat_alert", new Uv(30, 8)),
                    Map.entry("worried_low_hp", new Uv(40, 8)),
                    Map.entry("sleepy", new Uv(0, 15)),
                    Map.entry("eating_ore", new Uv(10, 15)),
                    Map.entry("idle", new Uv(20, 15)),
                    Map.entry("idle_blink", new Uv(30, 15)),
                    Map.entry("hurt", new Uv(40, 15)));

    // joints
    private static final PartPose RIG_POSE = PartPose.offset(0.0F, 24.0F, 0.0F);
    private static final PartPose RIGHT_LEG_POSE = PartPose.offset(-2.5F, -6.0F, 0.0F);
    private static final PartPose LEFT_LEG_POSE = PartPose.offset(2.5F, -6.0F, 0.0F);
    private static final PartPose BODY_POSE = PartPose.offset(0.0F, -6.0F, 0.0F);
    private static final PartPose HEAD_POSE = PartPose.offset(0.0F, -10.0F, 0.0F);
    private static final PartPose RIGHT_EAR_POSE = PartPose.offset(-6.5F, -4.0F, 0.0F);
    private static final PartPose LEFT_EAR_POSE = PartPose.offset(6.5F, -4.0F, 0.0F);
    private static final PartPose ANTENNA_POSE = PartPose.offset(0.0F, -8.0F, 0.0F);
    private static final PartPose BULB_POSE = PartPose.offset(0.0F, -3.0F, 0.0F);
    private static final PartPose RIGHT_ARM_POSE = PartPose.offset(-6.0F, -9.0F, 0.0F);
    private static final PartPose LEFT_ARM_POSE = PartPose.offset(6.0F, -9.0F, 0.0F);

    // ---- animation tuning (radians and texture pixels)
    // -------------------------------------------------------

    private static final float DEG = (float) (Math.PI / 180.0);
    private static final float QUARTER_TURN = (float) (Math.PI / 2.0);

    private static final float WALK_FREQUENCY = 0.6662F;
    private static final float LEG_SWING = 1.1F;
    private static final float ARM_SWING = 0.9F;
    private static final float WALK_BOB = 0.8F;
    private static final float ARM_REST_ANGLE = 0.05F;
    private static final Wave ARM_REST_SWAY = new Wave(0.07F, 0.03F);
    private static final float ARM_REST_SWAY_PHASE = 1.0F;
    private static final float CARRY_ARM_PITCH = -1.3F;
    private static final float CARRY_ARM_SPREAD = 0.12F;
    private static final Wave CARRY_BOB = new Wave(0.2F, 0.04F);

    private static final Pose HAPPY_POSE = new Pose(0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
    private static final Pose CURIOUS_POSE = new Pose(0.12F, 0.0F, 0.4F, 0.0F, 0.0F);
    private static final Pose FOCUSED_POSE = new Pose(0.0F, 0.25F, 0.0F, 0.0F, 0.0F);
    private static final Pose COMBAT_POSE = new Pose(0.2F, 0.1F, 0.0F, 0.0F, 0.25F);
    private static final Pose WORRIED_POSE = new Pose(0.0F, 0.25F, 0.0F, 0.25F, 0.0F);
    private static final Wave HAPPY_BOUNCE = new Wave(0.45F, 1.2F);
    private static final Wave HAPPY_SWAY = new Wave(0.3F, 0.08F);
    private static final Wave CURIOUS_GLANCE = new Wave(0.05F, 0.3F);
    private static final float FOCUSED_ARM_PITCH = -0.5F;
    private static final Wave FOCUSED_TYPING = new Wave(0.7F, 0.15F);
    private static final float STILL_SPEED = 0.1F;
    private static final float COMBAT_RIGHT_ARM_PITCH = -0.7F;
    private static final float COMBAT_LEFT_ARM_PITCH = -0.6F;
    private static final Wave COMBAT_GUARD = new Wave(0.5F, 0.06F);
    private static final Wave WORRIED_SHIVER = new Wave(1.7F, 0.03F);
    private static final Pose HURT_POSE = new Pose(0.22F, 0.5F, 0.0F, 0.0F, 0.0F);
    private static final Wave HURT_TREMBLE = new Wave(2.2F, 0.06F);
    private static final float HURT_TREMBLE_PHASE = 1.3F;
    private static final float HURT_SLUMP = 1.2F;
    private static final float HURT_ARM_PITCH = -0.6F;
    private static final float HURT_ARM_CLUTCH = 0.45F;
    private static final float ANTENNA_DROOP = 0.5F;
    private static final float BLEND_EPSILON = 0.001F;
    private static final int JOINT_CHANNELS = 6;
    private static final EnumRobotEmotion[] EMOTIONS = EnumRobotEmotion.values();

    private static final float IDLE_CYCLE_TICKS = 420.0F;
    private static final int IDLE_PHASE_STRIDE = 53;
    private static final float IDLE_MOVING_SPEED = 0.05F;
    private static final Window TILT_WINDOW = new Window(20.0F, 90.0F);
    private static final Window LOOK_WINDOW = new Window(160.0F, 260.0F);
    private static final Window STRETCH_WINDOW = new Window(320.0F, 380.0F);
    private static final float TILT_ROLL = 0.4F;
    private static final float TILT_PITCH = 0.1F;
    private static final float LOOK_SWEEP = 0.8F;
    private static final float STRETCH_ARM_PITCH = -2.7F;
    private static final float STRETCH_BODY_PITCH = -0.12F;
    private static final float STRETCH_HEAD_PITCH = -0.2F;

    private static final float SITTING_DROP = 4.5F;
    private static final float SITTING_LEG_YAW = 0.15F;
    private static final float SITTING_ARM_PITCH = -0.9F;
    private static final float SITTING_ARM_ROLL = 0.1F;
    private static final float SITTING_BODY_PITCH = 0.1F;
    private static final float SITTING_HEAD_PITCH = 0.15F;
    private static final float SITTING_HEAD_LOOK = 0.5F;

    private static final float SLEEPING_LIFT = -4.0F;
    private static final float SLEEPING_SHIFT = 12.0F;
    private static final Wave SLEEP_BREATH = new Wave(0.07F, 0.35F);
    private static final float SLEEPING_LEFT_LEG_PITCH = 0.05F;
    private static final float SLEEPING_ARM_ROLL = 0.15F;
    private static final float SLEEPING_HEAD_YAW = 0.5F;
    private static final float SLEEPING_HEAD_PITCH = 0.1F;
    private static final float SLEEPING_ANTENNA_PITCH = 0.5F;

    private static final Wave ANTENNA_NOD = new Wave(0.12F, 0.06F);
    private static final Wave ANTENNA_ROLL = new Wave(0.09F, 0.07F);
    private static final float ANTENNA_WALK_RATE = 1.3F;
    private static final float ANTENNA_WALK_SWAY = 0.12F;
    private static final Wave ANTENNA_HAPPY_WAGGLE = new Wave(0.8F, 0.2F);

    private static final float REACH_ARM_PITCH = -1.5F;
    private static final float DEPOSIT_ARM_PITCH = -1.2F;
    private static final float DEPOSIT_TOSS = -0.4F;
    private static final float REACH_BODY_PITCH = 0.25F;
    private static final float REACH_HEAD_PITCH = 0.2F;
    private static final float ABSORB_BOUNCE_CYCLES = 3.0F;
    private static final float ABSORB_BOUNCE_HEIGHT = 2.0F;
    private static final float ABSORB_ARM_PITCH = -0.9F;
    private static final float ABSORB_HUG = 0.7F;
    private static final float ABSORB_NOD_CYCLES = 6.0F;
    private static final float ABSORB_NOD = 0.3F;
    private static final float HARVEST_BEND = 0.7F;
    private static final float HARVEST_HEAD_PITCH = -0.3F;
    private static final float HARVEST_ARM_BASE = -0.5F;
    private static final float HARVEST_ARM_SWIPE = -1.2F;
    private static final float PRESS_ARM_PITCH = -1.55F;
    private static final float PRESS_TURN = 0.2F;
    private static final float WAVE_ARM_RAISE = 2.6F;
    private static final Wave WAVE_ARM_WAGGLE = new Wave(0.9F, 0.35F);
    private static final float WAVE_EASE_RATE = 5.0F;
    private static final float WAVE_HOP_CYCLES = 3.0F;
    private static final float WAVE_HOP_HEIGHT = 1.2F;

    private static final float HURT_BODY_PITCH = -0.35F;
    private static final float HURT_HEAD_PITCH = -0.3F;
    private static final Wave HURT_SHAKE = new Wave(2.5F, 0.08F);
    private static final float HURT_ARM_FLING = -0.5F;
    private static final float ATTACK_BODY_PITCH = 0.5F;
    private static final float ATTACK_RIGHT_ARM_PITCH = -2.0F;
    private static final float ATTACK_LEFT_ARM_PITCH = -0.6F;
    private static final float ATTACK_LUNGE = 2.0F;

    private static final int BLINK_PERIOD_TICKS = 80;
    private static final int BLINK_LENGTH_TICKS = 4;
    private static final int BLINK_PHASE_STRIDE = 17;
    private static final float HAND_BACK_OFF = -2.0F / 16.0F;

    private final EnumLayer layer;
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
    private final ModelPart dyedHeart;
    private final ModelPart dyedHeartLow;
    private final ModelPart dyedHeartShine;
    private final Map<String, ModelPart> faces = new LinkedHashMap<>();
    private final ModelPart[] blended;
    private final float[] standingPose;
    private final float[] postureMix;

    public RobotModel(final @NotNull ModelPart root, final @NotNull EnumLayer layer) {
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
        this.dyedHeart = this.body.getChild("dyed_heart");
        this.dyedHeartLow = this.body.getChild("dyed_heart_low");
        this.dyedHeartShine = this.body.getChild("dyed_heart_shine");
        for (final String name : FACE_CELLS.keySet()) {
            this.faces.put(name, this.head.getChild("face_" + name));
        }
        this.blended =
                new ModelPart[] {
                    this.rig,
                    this.body,
                    this.head,
                    this.rightArm,
                    this.leftArm,
                    this.rightLeg,
                    this.leftLeg
                };
        this.standingPose = new float[this.blended.length * JOINT_CHANNELS];
        this.postureMix = new float[this.blended.length * JOINT_CHANNELS];
    }

    /** The face cells of {@code robot_glow.png} as {part name, {u, v}}. */
    public static @NotNull Map<String, int[]> faceCells() {
        final Map<String, int[]> cells = new LinkedHashMap<>();
        FACE_CELLS.forEach((name, uv) -> cells.put(name, new int[] {uv.u, uv.v}));
        return cells;
    }

    // ---- geometry
    // --------------------------------------------------------------------------------------------

    public static @NotNull LayerDefinition createLayer(final @NotNull EnumLayer layer) {
        final MeshDefinition mesh = new MeshDefinition();
        final PartDefinition rig =
                mesh.getRoot().addOrReplaceChild("rig", CubeListBuilder.create(), RIG_POSE);
        buildRig(rig, layer);
        return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    private static CubeListBuilder box(
            final boolean draw, final Uv uv, final BoxSpec box, final boolean mirror) {
        if (!draw) {
            return CubeListBuilder.create();
        }
        return CubeListBuilder.create()
                .mirror(mirror)
                .texOffs(uv.u, uv.v)
                .addBox(box.x, box.y, box.z, box.width, box.height, box.depth);
    }

    private static CubeListBuilder frontQuad(final boolean draw, final Uv uv, final BoxSpec quad) {
        if (!draw) {
            return CubeListBuilder.create();
        }
        return CubeListBuilder.create()
                .texOffs(uv.u, uv.v)
                .addBox(
                        quad.x,
                        quad.y,
                        quad.z,
                        quad.width,
                        quad.height,
                        quad.depth,
                        Set.of(Direction.NORTH));
    }

    private static void buildRig(final PartDefinition rig, final EnumLayer layer) {
        final boolean chassis = layer == EnumLayer.BODY;
        rig.addOrReplaceChild("right_leg", box(chassis, LEG_UV, LEG_BOX, false), RIGHT_LEG_POSE);
        rig.addOrReplaceChild("left_leg", box(chassis, LEG_UV, LEG_BOX, true), LEFT_LEG_POSE);

        final PartDefinition torso =
                rig.addOrReplaceChild("body", box(chassis, TORSO_UV, TORSO_BOX, false), BODY_POSE);
        torso.addOrReplaceChild(
                "heart", frontQuad(layer == EnumLayer.HEART, HEART_UV, HEART_QUAD), PartPose.ZERO);
        torso.addOrReplaceChild(
                "heart_low",
                frontQuad(layer == EnumLayer.HEART, HEART_LOW_UV, HEART_QUAD),
                PartPose.ZERO);
        torso.addOrReplaceChild(
                "dyed_heart",
                frontQuad(layer == EnumLayer.HEART, DYED_HEART_UV, HEART_QUAD),
                PartPose.ZERO);
        torso.addOrReplaceChild(
                "dyed_heart_low",
                frontQuad(layer == EnumLayer.HEART, DYED_HEART_LOW_UV, HEART_QUAD),
                PartPose.ZERO);
        torso.addOrReplaceChild(
                "dyed_heart_shine",
                frontQuad(layer == EnumLayer.HEART_SHINE, DYED_HEART_SHINE_UV, HEART_QUAD),
                PartPose.ZERO);

        final PartDefinition head =
                torso.addOrReplaceChild("head", box(chassis, HEAD_UV, HEAD_BOX, false), HEAD_POSE);
        head.addOrReplaceChild("ear_right", box(chassis, EAR_UV, EAR_BOX, false), RIGHT_EAR_POSE);
        head.addOrReplaceChild("ear_left", box(chassis, EAR_UV, EAR_BOX, true), LEFT_EAR_POSE);
        final PartDefinition antenna =
                head.addOrReplaceChild("antenna", CubeListBuilder.create(), ANTENNA_POSE);
        antenna.addOrReplaceChild("stalk", box(chassis, STALK_UV, STALK_BOX, false), PartPose.ZERO);
        antenna.addOrReplaceChild("bulb", bulb(layer), BULB_POSE);
        for (final Map.Entry<String, Uv> cell : FACE_CELLS.entrySet()) {
            head.addOrReplaceChild(
                    "face_" + cell.getKey(),
                    frontQuad(layer == EnumLayer.FACE, cell.getValue(), FACE_QUAD),
                    PartPose.ZERO);
        }

        torso.addOrReplaceChild("right_arm", box(chassis, ARM_UV, ARM_BOX, false), RIGHT_ARM_POSE);
        torso.addOrReplaceChild("left_arm", box(chassis, ARM_UV, ARM_BOX, true), LEFT_ARM_POSE);
    }

    private static CubeListBuilder bulb(final EnumLayer layer) {
        if (layer == EnumLayer.BODY) {
            return box(true, BULB_UV, BULB_BOX, false);
        }
        if (layer == EnumLayer.BULB) {
            return CubeListBuilder.create()
                    .texOffs(BULB_UV.u, BULB_UV.v)
                    .addBox(
                            BULB_BOX.x,
                            BULB_BOX.y,
                            BULB_BOX.z,
                            BULB_BOX.width,
                            BULB_BOX.height,
                            BULB_BOX.depth,
                            new CubeDeformation(BULB_GLOW_GROW));
        }
        return CubeListBuilder.create();
    }

    public @NotNull EnumLayer layer() {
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
        poseStack.translate(0.0F, HAND_BACK_OFF, 0.0F);
    }

    // ---- animation
    // -------------------------------------------------------------------------------------------

    @Override
    public void setupAnim(final @NotNull RobotRenderState state) {
        super.setupAnim(state);
        final float t = state.ageInTicks;
        final float sit = unit(state.sitWeight);
        final float sleep = unit(state.sleepWeight);
        this.showFace(state);
        final boolean cracked = state.lowHealth || state.emotion == EnumRobotEmotion.HURT;
        final boolean dyed = state.dye != null;
        this.heart.visible = !cracked && !dyed;
        this.heartLow.visible = cracked && !dyed;
        this.dyedHeart.visible = !cracked && dyed;
        this.dyedHeartLow.visible = cracked && dyed;
        this.dyedHeartShine.visible = !cracked && dyed;
        this.poseStanding(state, t);
        if (sit > BLEND_EPSILON) {
            this.capture(this.standingPose);
            this.resetPose();
            this.poseSitting(state);
            this.mix(this.standingPose, 1.0F - sit);
        }
        if (sleep > BLEND_EPSILON) {
            this.capture(this.postureMix);
            this.resetPose();
            this.poseSleeping(t);
            this.mix(this.postureMix, 1.0F - sleep);
        }
        this.animateAntenna(state, t, sleep);
        this.applyActions(state, t, sleep);
        this.applyFlinchAndAttack(state);
    }

    private static float unit(final float weight) {
        return Mth.clamp(weight, 0.0F, 1.0F);
    }

    /** Writes every blended joint into {@code out}. */
    private void capture(final float[] out) {
        int at = 0;
        for (final ModelPart part : this.blended) {
            out[at++] = part.x;
            out[at++] = part.y;
            out[at++] = part.z;
            out[at++] = part.xRot;
            out[at++] = part.yRot;
            out[at++] = part.zRot;
        }
    }

    /** Sets every blended joint to {@code other} at {@code otherWeight} and itself at the rest. */
    private void mix(final float[] other, final float otherWeight) {
        final float own = 1.0F - otherWeight;
        int at = 0;
        for (final ModelPart part : this.blended) {
            part.x = other[at++] * otherWeight + part.x * own;
            part.y = other[at++] * otherWeight + part.y * own;
            part.z = other[at++] * otherWeight + part.z * own;
            part.xRot = other[at++] * otherWeight + part.xRot * own;
            part.yRot = other[at++] * otherWeight + part.yRot * own;
            part.zRot = other[at++] * otherWeight + part.zRot * own;
        }
    }

    private void showFace(final RobotRenderState state) {
        String shown = state.emotion.texturePart();
        if (state.emotion == EnumRobotEmotion.IDLE_BLINK) {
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
        final float carry = unit(state.carryWeight);
        this.rightLeg.xRot = Mth.cos(walk) * LEG_SWING * speed;
        this.leftLeg.xRot = Mth.cos(walk + Mth.PI) * LEG_SWING * speed;
        this.rig.y -= Math.abs(Mth.sin(walk)) * WALK_BOB * speed;
        this.head.xRot = state.xRot * DEG;
        this.head.yRot = state.yRot * DEG;

        final float bob = CARRY_BOB.at(t);
        this.rightArm.xRot =
                Mth.lerp(carry, Mth.cos(walk + Mth.PI) * ARM_SWING * speed, CARRY_ARM_PITCH + bob);
        this.leftArm.xRot =
                Mth.lerp(carry, Mth.cos(walk) * ARM_SWING * speed, CARRY_ARM_PITCH - bob);
        this.rightArm.zRot =
                Mth.lerp(carry, ARM_REST_ANGLE + ARM_REST_SWAY.at(t), -CARRY_ARM_SPREAD);
        this.leftArm.zRot =
                Mth.lerp(
                        carry,
                        -ARM_REST_ANGLE - ARM_REST_SWAY.at(t + ARM_REST_SWAY_PHASE),
                        CARRY_ARM_SPREAD);

        float calm = 0.0F;
        for (final EnumRobotEmotion shown : EMOTIONS) {
            final float w = state.emotionWeight(shown);
            if (w <= BLEND_EPSILON) {
                continue;
            }
            switch (shown) {
                case HAPPY -> {
                    this.applyPose(HAPPY_POSE, w);
                    this.rig.y -= HAPPY_BOUNCE.bounce(t) * w;
                    this.head.zRot += HAPPY_SWAY.at(t) * w;
                }
                case CURIOUS -> {
                    this.applyPose(CURIOUS_POSE, w);
                    this.head.yRot += CURIOUS_GLANCE.at(t) * w;
                }
                case FOCUSED_WORKING -> {
                    this.applyPose(FOCUSED_POSE, w);
                    final float typing = w * (1.0F - carry) * (1.0F - unit(speed / STILL_SPEED));
                    this.rightArm.xRot =
                            Mth.lerp(
                                    typing,
                                    this.rightArm.xRot,
                                    FOCUSED_ARM_PITCH + FOCUSED_TYPING.at(t));
                    this.leftArm.xRot =
                            Mth.lerp(
                                    typing,
                                    this.leftArm.xRot,
                                    FOCUSED_ARM_PITCH - FOCUSED_TYPING.at(t));
                }
                case COMBAT_ALERT -> {
                    this.applyPose(COMBAT_POSE, w);
                    this.rightArm.xRot =
                            Mth.lerp(
                                    w,
                                    this.rightArm.xRot,
                                    COMBAT_RIGHT_ARM_PITCH + COMBAT_GUARD.at(t));
                    this.leftArm.xRot = Mth.lerp(w, this.leftArm.xRot, COMBAT_LEFT_ARM_PITCH);
                }
                case WORRIED_LOW_HP -> {
                    this.applyPose(WORRIED_POSE, w);
                    this.body.zRot += WORRIED_SHIVER.at(t) * w;
                }
                case HURT -> this.poseHurt(w, t);
                default -> calm += w;
            }
        }
        this.idleVariety(state, t, speed, carry, calm);
    }

    /** Hunched and bowed, arms drawn in over the chest, trembling and sunk a little lower. */
    private void poseHurt(final float w, final float t) {
        this.applyPose(HURT_POSE, w);
        this.body.zRot += HURT_TREMBLE.at(t) * w;
        this.head.zRot += HURT_TREMBLE.at(t + HURT_TREMBLE_PHASE) * w;
        this.rig.y += HURT_SLUMP * w;
        this.rightArm.xRot = Mth.lerp(w, this.rightArm.xRot, HURT_ARM_PITCH);
        this.leftArm.xRot = Mth.lerp(w, this.leftArm.xRot, HURT_ARM_PITCH);
        this.rightArm.zRot -= HURT_ARM_CLUTCH * w;
        this.leftArm.zRot += HURT_ARM_CLUTCH * w;
    }

    private void applyPose(final Pose pose, final float weight) {
        this.body.xRot += pose.bodyPitch * weight;
        this.head.xRot += pose.headPitch * weight;
        this.head.zRot += pose.headRoll * weight;
        this.rightArm.zRot += pose.armSpread * weight;
        this.leftArm.zRot -= pose.armSpread * weight;
        this.rightLeg.xRot -= pose.legStride * weight;
        this.leftLeg.xRot += pose.legStride * weight;
    }

    /**
     * Three idle animations that take turns: a curious head tilt, a look around and a stretch. They
     * fade out as the companion starts walking or carrying.
     */
    private void idleVariety(
            final RobotRenderState state,
            final float t,
            final float speed,
            final float carry,
            final float weight) {
        final float still = weight * (1.0F - carry) * (1.0F - unit(speed / IDLE_MOVING_SPEED));
        if (still <= BLEND_EPSILON) {
            return;
        }
        final float phase =
                Math.floorMod((int) t + state.idlePhase * IDLE_PHASE_STRIDE, (int) IDLE_CYCLE_TICKS)
                        + t % 1.0F;
        if (TILT_WINDOW.contains(phase)) {
            final float swing = Mth.sin(TILT_WINDOW.progress(phase) * Mth.PI) * still;
            this.head.zRot += swing * TILT_ROLL;
            this.head.xRot += swing * TILT_PITCH;
        } else if (LOOK_WINDOW.contains(phase)) {
            final float p = LOOK_WINDOW.progress(phase);
            this.head.yRot += Mth.sin(p * Mth.TWO_PI) * LOOK_SWEEP * Mth.sin(p * Mth.PI) * still;
        } else if (STRETCH_WINDOW.contains(phase)) {
            final float swing = Mth.sin(STRETCH_WINDOW.progress(phase) * Mth.PI) * still;
            this.rightArm.xRot = Mth.lerp(swing, this.rightArm.xRot, STRETCH_ARM_PITCH);
            this.leftArm.xRot = Mth.lerp(swing, this.leftArm.xRot, STRETCH_ARM_PITCH);
            this.body.xRot += STRETCH_BODY_PITCH * swing;
            this.head.xRot += STRETCH_HEAD_PITCH * swing;
        }
    }

    private void poseSitting(final RobotRenderState state) {
        this.rig.y += SITTING_DROP;
        this.rightLeg.xRot = -QUARTER_TURN;
        this.leftLeg.xRot = -QUARTER_TURN;
        this.rightLeg.yRot = -SITTING_LEG_YAW;
        this.leftLeg.yRot = SITTING_LEG_YAW;
        this.rightArm.xRot = SITTING_ARM_PITCH;
        this.leftArm.xRot = SITTING_ARM_PITCH;
        this.rightArm.zRot = SITTING_ARM_ROLL;
        this.leftArm.zRot = -SITTING_ARM_ROLL;
        this.body.xRot = SITTING_BODY_PITCH;
        this.head.xRot = state.xRot * DEG * SITTING_HEAD_LOOK + SITTING_HEAD_PITCH;
        this.head.yRot = state.yRot * DEG * SITTING_HEAD_LOOK;
    }

    /** Powered down on its back, head turned to one side, arms resting by its sides. */
    private void poseSleeping(final float t) {
        this.rig.xRot = -QUARTER_TURN;
        this.rig.z -= SLEEPING_SHIFT;
        this.rig.y += SLEEPING_LIFT + SLEEP_BREATH.at(t);
        this.leftLeg.xRot = SLEEPING_LEFT_LEG_PITCH;
        this.rightArm.zRot = SLEEPING_ARM_ROLL;
        this.leftArm.zRot = -SLEEPING_ARM_ROLL;
        this.head.yRot = SLEEPING_HEAD_YAW;
        this.head.xRot = SLEEPING_HEAD_PITCH;
    }

    private void animateAntenna(final RobotRenderState state, final float t, final float sleep) {
        final float walk = Math.min(state.walkAnimationSpeed, 1.0F);
        this.antenna.xRot +=
                ANTENNA_NOD.at(t)
                        + Mth.sin(state.walkAnimationPos * ANTENNA_WALK_RATE)
                                * ANTENNA_WALK_SWAY
                                * walk;
        this.antenna.zRot += ANTENNA_ROLL.at(t);
        this.antenna.zRot +=
                ANTENNA_HAPPY_WAGGLE.at(t) * state.emotionWeight(EnumRobotEmotion.HAPPY);
        this.antenna.xRot += ANTENNA_DROOP * state.emotionWeight(EnumRobotEmotion.HURT);
        this.antenna.xRot = Mth.lerp(sleep, this.antenna.xRot, SLEEPING_ANTENNA_PITCH);
    }

    private void applyActions(final RobotRenderState state, final float t, final float sleep) {
        final float chest = state.actionProgress(EnumRobotAction.REACH_CHEST);
        final float deposit = state.actionProgress(EnumRobotAction.DEPOSIT);
        final float reach = Math.max(chest, deposit);
        if (reach >= 0.0F) {
            final float w = Mth.sin(reach * Mth.PI);
            final float pitch =
                    deposit >= 0.0F
                            ? DEPOSIT_ARM_PITCH * w + DEPOSIT_TOSS * Mth.sin(reach * Mth.TWO_PI)
                            : REACH_ARM_PITCH * w;
            this.rightArm.xRot = Mth.lerp(w, this.rightArm.xRot, pitch);
            this.leftArm.xRot = Mth.lerp(w, this.leftArm.xRot, pitch);
            this.body.xRot += REACH_BODY_PITCH * w;
            this.head.xRot += REACH_HEAD_PITCH * w;
        }
        final float absorb = state.actionProgress(EnumRobotAction.ABSORB);
        if (absorb >= 0.0F) {
            final float fade = 1.0F - absorb;
            final float w = Mth.sin(absorb * Mth.PI);
            this.rig.y -=
                    Math.abs(Mth.sin(absorb * Mth.PI * ABSORB_BOUNCE_CYCLES))
                            * ABSORB_BOUNCE_HEIGHT
                            * fade;
            this.rightArm.xRot = Mth.lerp(w, this.rightArm.xRot, ABSORB_ARM_PITCH);
            this.leftArm.xRot = Mth.lerp(w, this.leftArm.xRot, ABSORB_ARM_PITCH);
            this.rightArm.zRot -= ABSORB_HUG * w;
            this.leftArm.zRot += ABSORB_HUG * w;
            this.head.xRot += ABSORB_NOD * Mth.sin(absorb * Mth.PI * ABSORB_NOD_CYCLES) * fade;
        }
        final float harvest = state.actionProgress(EnumRobotAction.HARVEST);
        if (harvest >= 0.0F) {
            final float w = Mth.sin(harvest * Mth.PI);
            this.body.xRot += HARVEST_BEND * w;
            this.head.xRot += HARVEST_HEAD_PITCH * w;
            this.rightArm.xRot =
                    Mth.lerp(
                            w,
                            this.rightArm.xRot,
                            HARVEST_ARM_BASE + HARVEST_ARM_SWIPE * Mth.sin(harvest * Mth.TWO_PI));
        }
        final float press = state.actionProgress(EnumRobotAction.PRESS);
        if (press >= 0.0F) {
            final float w = Mth.sin(press * Mth.PI);
            this.rightArm.xRot = Mth.lerp(w, this.rightArm.xRot, PRESS_ARM_PITCH);
            this.body.yRot -= PRESS_TURN * w;
        }
        final float wave = state.actionProgress(EnumRobotAction.WAVE);
        if (wave >= 0.0F) {
            final float ease =
                    Math.min(1.0F, Math.min(wave * WAVE_EASE_RATE, (1.0F - wave) * WAVE_EASE_RATE))
                            * (1.0F - sleep);
            this.rightArm.xRot = Mth.lerp(ease, this.rightArm.xRot, 0.0F);
            this.rightArm.zRot =
                    Mth.lerp(ease, this.rightArm.zRot, WAVE_ARM_RAISE + WAVE_ARM_WAGGLE.at(t));
            this.rig.y -=
                    Math.abs(Mth.sin(wave * Mth.PI * WAVE_HOP_CYCLES))
                            * WAVE_HOP_HEIGHT
                            * (1.0F - sleep);
        }
    }

    private void applyFlinchAndAttack(final RobotRenderState state) {
        final float flinch = state.flinch;
        if (Math.abs(flinch) > BLEND_EPSILON) {
            this.body.xRot += HURT_BODY_PITCH * flinch;
            this.head.xRot += HURT_HEAD_PITCH * flinch;
            this.body.zRot += HURT_SHAKE.at(state.ageInTicks) * flinch;
            this.rightArm.xRot += HURT_ARM_FLING * flinch;
            this.leftArm.xRot += HURT_ARM_FLING * flinch;
        }
        if (state.swingAnimation > 0.0F) {
            final float w = Mth.sin(state.swingAnimation * Mth.PI);
            this.body.xRot += ATTACK_BODY_PITCH * w;
            this.rightArm.xRot = Mth.lerp(w, this.rightArm.xRot, ATTACK_RIGHT_ARM_PITCH);
            this.leftArm.xRot = Mth.lerp(w, this.leftArm.xRot, ATTACK_LEFT_ARM_PITCH);
            this.rig.z -= ATTACK_LUNGE * w;
        }
    }
}
