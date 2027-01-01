package io.github.brainage04.robobuddy.robot.work;

import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import io.github.brainage04.robobuddy.robot.EnumRobotMilestone;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.Container;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Walks to a container, opens it, moves items at the half-way mark and closes it. The whole visit
 * takes {@value WorkContext#CONTAINER_INTERACT_TICKS} ticks, where the vanilla Copper Golem takes
 * 60 (TransportItemsBetweenContainers.TARGET_INTERACTION_TIME).
 */
abstract class ContainerTask extends WorkTask {
    private static final int TRANSFER_TICK = WorkContext.CONTAINER_INTERACT_TICKS / 2;
    private static final int REPATH_TICKS = 10;
    private static final int MAX_WALK_TICKS = 400;

    private @Nullable ContainerTarget target;
    private boolean opened;
    private int walkTicks;
    private int interactTicks;

    ContainerTask(final WorkContext context) {
        super(context);
    }

    protected abstract @Nullable ContainerTarget choose();

    /** Moves items at the half-way mark. Returns how many items moved. */
    protected abstract int transfer(ContainerTarget target);

    protected abstract EnumRobotAction action();

    protected abstract SoundEvent sound();

    /** The custom statistic that counts the items this task moves. */
    protected abstract Identifier statistic();

    /** The milestone the owner earns for the first visit that moves items, or null for none. */
    protected @Nullable EnumRobotMilestone milestone() {
        return null;
    }

    protected void finished(final ContainerTarget visited, final int moved) {}

    @Override
    public boolean start() {
        this.target = this.choose();
        this.walkTicks = 0;
        this.interactTicks = 0;
        this.opened = false;
        if (this.target == null) {
            return false;
        }
        if (!this.context.moveNear(this.target.pos()) && !this.context.isNear(this.target.pos())) {
            this.context.block(this.target.pos());
            this.target = null;
            return false;
        }
        return true;
    }

    @Override
    public boolean tick() {
        if (this.target != null && this.needsRevalidation()) {
            final ContainerTarget fresh =
                    ContainerScanner.targetAt(this.context.level, this.target.pos());
            if (fresh == null) {
                this.context.block(this.target.pos());
                this.close();
                return true;
            }
            this.target = fresh;
        }
        final ContainerTarget visiting = this.target;
        if (visiting == null) {
            return true;
        }
        if (this.interactTicks == 0 && !this.context.isNear(visiting.pos())) {
            if (++this.walkTicks > MAX_WALK_TICKS) {
                this.context.block(visiting.pos());
                return true;
            }
            if (this.walkTicks % REPATH_TICKS == 0 && !this.context.moveNear(visiting.pos())) {
                this.context.block(visiting.pos());
                return true;
            }
            return false;
        }
        this.context.robot.getNavigation().stop();
        this.context.robot.getLookControl().setLookAt(Vec3.atCenterOf(visiting.pos()));
        this.interactTicks++;
        if (this.interactTicks == 1) {
            visiting.container().startOpen(this.context.robot);
            this.context.robot.setOpenedContainerPos(visiting.pos());
            this.opened = true;
            this.context.robot.triggerAction(this.action());
        }
        if (this.interactTicks == TRANSFER_TICK) {
            final int moved = this.transfer(visiting);
            this.context.robot.playSoundAt(this.sound(), 1.0F);
            if (moved == 0) {
                this.context.block(visiting.pos());
            } else {
                this.context.robot.gameEvent(GameEvent.ENTITY_ACTION);
                this.context.robot.recordAction(this.statistic(), moved, this.milestone());
            }
            this.finished(visiting, moved);
        }
        if (this.interactTicks >= WorkContext.CONTAINER_INTERACT_TICKS) {
            this.close();
            return true;
        }
        return false;
    }

    /** Looks the container up again when it is about to be opened and again before items move. */
    private boolean needsRevalidation() {
        return this.interactTicks == TRANSFER_TICK - 1
                || this.interactTicks == 0
                        && this.target != null
                        && this.context.isNear(this.target.pos());
    }

    @Override
    public void stop() {
        this.close();
    }

    private void close() {
        final ContainerTarget visiting = this.target;
        if (visiting != null && this.opened) {
            final Container container = visiting.container();
            if (container.getEntitiesWithContainerOpen().contains(this.context.robot)) {
                container.stopOpen(this.context.robot);
            }
            this.context.robot.setOpenedContainerPos(null);
        }
        this.opened = false;
        this.target = null;
    }
}
