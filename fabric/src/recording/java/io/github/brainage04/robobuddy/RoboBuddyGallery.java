package io.github.brainage04.robobuddy;

import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.GalleryCamp;
import io.github.brainage04.minecraftmodconventions.GalleryKit;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import io.github.brainage04.minecraftmodconventions.NaturalGallery;
import io.github.brainage04.robobuddy.client.renderer.RobotGlow;
import io.github.brainage04.robobuddy.client.renderer.RobotRenderState;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import io.github.brainage04.robobuddy.robot.EnumRobotMode;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Takes the five store pictures of RoboBuddy, each in another place. */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class RoboBuddyGallery implements FabricClientGameTest {
    // The places are picked for the clearing-frozen-peak-ring world in gallery-worlds.json.
    private static final GalleryView PLAINS = new GalleryView(104.5D, 93.0D, 0.5D, -16.0F, 12.0F);
    private static final GalleryView TAIGA = new GalleryView(512.5D, 71.0D, 920.5D, 74.0F, 14.0F);
    private static final GalleryView BADLANDS =
            new GalleryView(-6895.5D, 87.0D, 3000.5D, -16.0F, 10.0F);
    private static final GalleryView MEADOW =
            new GalleryView(-1903.5D, 94.0D, 1704.5D, 96.4F, 12.0F);
    private static final GalleryView HILLTOP =
            new GalleryView(-10.5D, 120.0D, -290.5D, 131.6F, 12.0F);

    private static final List<EnumRobotEmotion> MOODS =
            List.of(
                    EnumRobotEmotion.HAPPY,
                    EnumRobotEmotion.CURIOUS,
                    EnumRobotEmotion.FOCUSED_WORKING,
                    EnumRobotEmotion.COMBAT_ALERT,
                    EnumRobotEmotion.WORRIED_LOW_HP);
    private static final List<DyeColor> DYES =
            List.of(
                    DyeColor.RED,
                    DyeColor.ORANGE,
                    DyeColor.LIME,
                    DyeColor.LIGHT_BLUE,
                    DyeColor.PINK);

    private static final int ITEM_NAME_TICKS = 45;
    private static final int FIGHT_TIMEOUT_TICKS = 200;
    private static final int FRESH_HIT_TICKS = 6;
    private static final int FOREVER_TICKS = 1_000_000;
    private static final float BRIGHT_HEART = 0.9F;
    private static final double GROUP_DISTANCE = 3.4D;
    private static final double GROUP_SPACING = 1.25D;
    private static final double SCENE_SIZE = 48.0D;

    private NaturalGallery gallery;

    @Override
    public void runTest(final ClientGameTestContext context) {
        // film-setting: the guard picture needs a husk, and nothing else spawns
        NaturalGallery.run(context, Difficulty.NORMAL, _ -> PLAINS, this::takePictures);
    }

    private void takePictures(final NaturalGallery session) {
        this.gallery = session;
        this.picture(
                "01-companion",
                PLAINS,
                viewer -> this.pose(viewer, PLAINS, 1.9D, 0.3D, EnumRobotEmotion.HAPPY));
        this.picture("02-sorts-chests", TAIGA, this::sorting);
        this.guard();
        this.picture(
                "04-moods",
                BADLANDS,
                viewer -> {
                    for (int index = 0; index < MOODS.size(); index++) {
                        this.pose(
                                viewer,
                                BADLANDS,
                                GROUP_DISTANCE,
                                inRow(index, MOODS.size()),
                                MOODS.get(index));
                    }
                });
        this.picture(
                "05-dyes",
                HILLTOP,
                viewer -> {
                    for (int index = 0; index < DYES.size(); index++) {
                        this.pose(
                                        viewer,
                                        HILLTOP,
                                        GROUP_DISTANCE,
                                        inRow(index, DYES.size()),
                                        EnumRobotEmotion.IDLE_BLINK)
                                .setDye(DYES.get(index));
                    }
                });
    }

    private void sorting(final ServerPlayer viewer) {
        final Direction ahead = Direction.fromYRot(TAIGA.yaw());
        final Block[] chests = {
            Blocks.COPPER_CHEST.weathering().unaffected(), Blocks.CHEST, Blocks.CHEST
        };
        for (int index = 0; index < chests.length; index++) {
            final BlockPos chest =
                    BlockPos.containing(TAIGA.position())
                            .relative(ahead, 4)
                            .relative(ahead.getClockWise(), 2 * (index - 1));
            viewer.level()
                    .setBlockAndUpdate(
                            chest,
                            chests[index]
                                    .defaultBlockState()
                                    .setValue(ChestBlock.FACING, ahead.getOpposite()));
        }
        this.pose(viewer, TAIGA, 2.4D, 0.4D, EnumRobotEmotion.FOCUSED_WORKING)
                .getInventory()
                .setItem(0, new ItemStack(Items.OAK_PLANKS, 16));
    }

    /** A real fight: the picture is taken right after a hit. */
    private void guard() {
        final String shot = "03-guards-you";
        if (!this.gallery.wants(shot)) {
            return;
        }
        this.arrive(
                MEADOW,
                viewer -> {
                    final ServerLevel level = viewer.level();
                    final Vec3 at = MEADOW.at(3.6D, 1.1D, 0.0D);
                    final Husk husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
                    husk.snapTo(at.x, at.y, at.z, MEADOW.yaw() - 90.0F, 0.0F);
                    husk.setYHeadRot(husk.getYRot());
                    husk.setNoAi(true);
                    level.addFreshEntity(husk);
                });
        this.gallery.onServer(
                viewer ->
                        add(viewer, MEADOW.at(3.2D, -1.0D, 0.0D), MEADOW.yaw() + 90.0F)
                                .setMode(EnumRobotMode.WORK));
        for (int tick = 0; tick < FIGHT_TIMEOUT_TICKS; tick++) {
            this.gallery.context().waitTick();
            final boolean hit =
                    this.gallery
                            .server()
                            .computeOnServer(
                                    server ->
                                            near(server.overworld(), Husk.class, MEADOW).stream()
                                                    .anyMatch(
                                                            husk ->
                                                                    husk.hurtTime
                                                                            >= FRESH_HIT_TICKS));
            if (hit) {
                this.gallery.capture(shot);
                return;
            }
        }
        throw new AssertionError("The companion never hit the husk");
    }

    private void picture(
            final String shot, final GalleryView view, final Consumer<ServerPlayer> scene) {
        if (!this.gallery.wants(shot)) {
            return;
        }
        this.arrive(view, scene);
        this.gallery.requireViewer(view);
        this.gallery.context().waitFor(client -> heartsAreBright(client, view));
        this.gallery.capture(shot);
    }

    /** The hearts beat, and at the dark end of a beat their colour does not show. */
    private static boolean heartsAreBright(final Minecraft client, final GalleryView view) {
        final List<RobotEntity> robots =
                client.level.getEntitiesOfClass(RobotEntity.class, sceneOf(view));
        return !robots.isEmpty()
                && robots.stream()
                        .map(robot -> client.getEntityRenderDispatcher().extractEntity(robot, 1.0F))
                        .allMatch(
                                state ->
                                        RobotGlow.heartBrightness((RobotRenderState) state)
                                                > BRIGHT_HEART);
    }

    private void arrive(final GalleryView view, final Consumer<ServerPlayer> scene) {
        this.gallery.onServer(
                viewer -> {
                    kit().equip(viewer);
                    view.place(viewer);
                });
        this.gallery.look(view, CameraType.FIRST_PERSON);
        this.gallery.settle();
        // An entity made before the viewer is there is saved with its chunk and comes back as
        // another entity.
        this.gallery.onServer(
                viewer -> {
                    // An animal that walks by pushes the viewer.
                    near(viewer.level(), Mob.class, view).forEach(Entity::discard);
                    view.place(viewer);
                    final BlockPos feet = BlockPos.containing(view.position());
                    GalleryCamp.levelGround(
                            viewer.level(),
                            feet.relative(Direction.fromYRot(view.yaw()), 3),
                            viewer.level().getBlockState(feet.below()));
                    scene.accept(viewer);
                });
        this.gallery.settle();
        this.gallery.context().waitTicks(ITEM_NAME_TICKS);
        ClientGameTestCommands.clearChat(this.gallery.context());
    }

    /** A companion that stands still and faces the viewer. */
    private RobotEntity pose(
            final ServerPlayer viewer,
            final GalleryView view,
            final double ahead,
            final double toTheRight,
            final EnumRobotEmotion emotion) {
        final Vec3 at = view.at(ahead, toTheRight, 0.0D);
        final RobotEntity robot = add(viewer, at, GalleryView.yawTowards(at, view.position()));
        robot.setNoAi(true);
        robot.express(emotion, FOREVER_TICKS);
        return robot;
    }

    private static RobotEntity add(final ServerPlayer viewer, final Vec3 at, final float yaw) {
        final RobotEntity robot =
                ModEntities.ROBOT.create(viewer.level(), EntitySpawnReason.COMMAND);
        robot.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        robot.setYBodyRot(yaw);
        robot.setYHeadRot(yaw);
        robot.tame(viewer);
        robot.setMode(EnumRobotMode.FOLLOW);
        viewer.level().addFreshEntity(robot);
        return robot;
    }

    private static double inRow(final int index, final int count) {
        return (index - (count - 1) / 2.0D) * GROUP_SPACING;
    }

    private static <T extends Entity> List<T> near(
            final ServerLevel level, final Class<T> type, final GalleryView view) {
        return level.getEntitiesOfClass(type, sceneOf(view));
    }

    private static AABB sceneOf(final GalleryView view) {
        return AABB.ofSize(view.position(), SCENE_SIZE, SCENE_SIZE, SCENE_SIZE);
    }

    private static GalleryKit kit() {
        return GalleryKit.wearing(
                        Items.IRON_HELMET,
                        Items.DIAMOND_CHESTPLATE,
                        Items.IRON_LEGGINGS,
                        Items.DIAMOND_BOOTS)
                .hotbar(
                        stack(Items.DIAMOND_SWORD, 1),
                        stack(Items.IRON_AXE, 1),
                        stack(Items.IRON_SHOVEL, 1),
                        stack(Items.DIAMOND_PICKAXE, 1),
                        stack(Items.BREAD, 23),
                        stack(Items.GOLDEN_APPLE, 3),
                        stack(Items.LAVA_BUCKET, 1),
                        stack(Items.COBBLESTONE, 52),
                        stack(Items.WATER_BUCKET, 1))
                .vitals(18.0F, 17, 14, 0.4F, 0.0F);
    }

    private static ItemStack stack(final Item item, final int count) {
        return new ItemStack(item, count);
    }
}
