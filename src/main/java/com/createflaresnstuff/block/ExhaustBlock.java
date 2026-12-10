package com.createflaresnstuff.block;

import java.util.EnumMap;
import java.util.Map;

import com.createflaresnstuff.exhaust.ExhaustBlockEntity;
import com.createflaresnstuff.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Abgasrohr. Zeigt in die Richtung der angeklickten Flaeche und stoesst CO2 als Rauch aus. */
public class ExhaustBlock extends DirectionalBlock implements EntityBlock {
    /** true, solange CO2 ausgestossen wird (steuert die Rauchpartikel auf dem Client). */
    public static final BooleanProperty ACTIVE = BlockStateProperties.LIT;

    public static final MapCodec<ExhaustBlock> CODEC = simpleCodec(ExhaustBlock::new);

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction dir : Direction.values()) {
            SHAPES.put(dir, Shapes.or(
                    rotatedBox(dir, 3, 0, 3, 13, 3, 13),
                    rotatedBox(dir, 4, 0, 4, 12, 15, 12)));
        }
    }

    public ExhaustBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(ACTIVE, false));
    }

    @Override
    protected MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ExhaustBlockEntity(pos, state);
    }

    @Override
    @Nullable
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.EXHAUST.get()) {
            return null;
        }
        BlockEntityTicker<ExhaustBlockEntity> ticker = level.isClientSide
                ? ExhaustBlockEntity::clientTick
                : ExhaustBlockEntity::serverTick;
        return (BlockEntityTicker<T>) ticker;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** Box im "nach oben"-Modell (Pixel), gedreht auf die gegebene Richtung. */
    private static VoxelShape rotatedBox(Direction dir, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (dir) {
            case UP -> Block.box(x1, y1, z1, x2, y2, z2);
            case DOWN -> Block.box(x1, 16 - y2, z1, x2, 16 - y1, z2);
            case NORTH -> Block.box(x1, z1, 16 - y2, x2, z2, 16 - y1);
            case SOUTH -> Block.box(x1, z1, y1, x2, z2, y2);
            case WEST -> Block.box(16 - y2, z1, x1, 16 - y1, z2, x2);
            case EAST -> Block.box(y1, z1, x1, y2, z2, x2);
        };
    }
}
