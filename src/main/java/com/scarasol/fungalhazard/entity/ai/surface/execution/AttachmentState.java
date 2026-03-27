package com.scarasol.fungalhazard.entity.ai.surface.execution;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.EnumSet;

public record AttachmentState(
        Direction primarySide,
        EnumSet<Direction> availableSides,
        boolean transitioning,
        Direction transitionFrom,
        Direction transitionTo,
        int sideLockTicks,
        BlockPos lastStableAnchor
) {

    public AttachmentState {
        availableSides = availableSides.isEmpty() ? EnumSet.noneOf(Direction.class) : EnumSet.copyOf(availableSides);
    }

    public static AttachmentState anchored(Direction side, BlockPos anchor) {
        return new AttachmentState(side, EnumSet.of(side), false, side, side, 0, anchor);
    }
}
