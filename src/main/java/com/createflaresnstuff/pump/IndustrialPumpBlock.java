package com.createflaresnstuff.pump;

import com.createflaresnstuff.registry.ModBlockEntities;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Industriepumpe: verhaelt sich wie Creates Mechanical Pump, befoerdert Fluide aber mit
 * Drehzahl x {@code industrialPump.rpmMultiplier} (siehe IndustrialPumpBlockEntity).
 */
public class IndustrialPumpBlock extends PumpBlock {
    private static final VoxelShape SHAPE_Y = Block.box(1, 0, 1, 15, 16, 15);
    private static final VoxelShape SHAPE_X = Block.box(0, 1, 1, 16, 15, 15);
    private static final VoxelShape SHAPE_Z = Block.box(1, 1, 0, 15, 15, 16);

    public IndustrialPumpBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction.Axis axis = state.getValue(FACING).getAxis();
        return switch (axis) {
            case X -> SHAPE_X;
            case Y -> SHAPE_Y;
            case Z -> SHAPE_Z;
        };
    }

    @Override
    public Class<PumpBlockEntity> getBlockEntityClass() {
        return PumpBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PumpBlockEntity> getBlockEntityType() {
        return ModBlockEntities.INDUSTRIAL_PUMP.get();
    }
}
