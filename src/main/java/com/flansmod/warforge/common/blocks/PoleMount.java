package com.flansmod.warforge.common.blocks;

import com.flansmod.warforge.common.Content;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Where the flag pole stands in a block, and how much longer the shaft is so the banner keeps its height.
 * x/y/z: render translation in blocks.
 */
public record PoleMount(double x, double y, double z, float extraLength, boolean pedestal) {
    private static final PoleMount ON_TOP = new PoleMount(0.5D, PoleGeometry.BASE_TRANSLATE, 0.5D, 0.0F, true);

    public static PoleMount of(BlockState state) {
        Block block = state.getBlock();
        Direction facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.SOUTH;
        if (block == Content.basicClaimBlock) return shaftOnly(facing, 5.0D, -6.0D);
        if (block == Content.reinforcedClaimBlock) return shaftOnly(facing, 5.0D, -8.5D);
        if (block == Content.citadelBlock) return shaftOnly(facing, 0.0D, -13.0D);
        if (block == Content.siegeCampBlock) return shaftOnly(facing, -7.0D, -9.5D);
        return ON_TOP;
    }

    /** @param px offset from block centre in model pixels for a south-facing block */
    private static PoleMount shaftOnly(Direction facing, double px, double pz) {
        double x = px / 16.0D;
        double z = pz / 16.0D;
        double y = -PoleGeometry.MODEL_SCALE * PoleGeometry.SHAFT_BASE_Y;
        float extra = (float) ((PoleGeometry.BASE_TRANSLATE - y) / PoleGeometry.MODEL_SCALE);
        return switch (facing) {
            case WEST -> new PoleMount(0.5D - z, y, 0.5D + x, extra, false);
            case NORTH -> new PoleMount(0.5D - x, y, 0.5D - z, extra, false);
            case EAST -> new PoleMount(0.5D + z, y, 0.5D - x, extra, false);
            default -> new PoleMount(0.5D + x, y, 0.5D + z, extra, false);
        };
    }
}
