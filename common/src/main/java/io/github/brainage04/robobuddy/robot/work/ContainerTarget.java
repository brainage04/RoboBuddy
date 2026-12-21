package io.github.brainage04.robobuddy.robot.work;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;

/** A chest or barrel the companion can use. {@code input} containers are emptied, never filled. */
public record ContainerTarget(BlockPos pos, Container container, boolean input) {}
