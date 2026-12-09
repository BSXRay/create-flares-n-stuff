package com.createflaresnstuff.block;

import com.createflaresnstuff.registry.ModBlockEntities;
import com.createflaresnstuff.flare.FlareBlockEntity;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

public class FlareBlock extends DirectionalBlock implements IBE<FlareBlockEntity>, IWrenchable {
    public static final MapCodec<FlareBlock> CODEC = simpleCodec(FlareBlock::new);
    /** Brennt gerade: der Block leuchtet dann wie eine Flare. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    // Hitbox fuer facing=north (Front bei z=0, Duese bei z=16), wird fuer alle Richtungen gedreht.
    private static final double[][] NORTH_BOXES = {
            {2, 2, 0, 14, 14, 2},
            {1, 1, 2, 15, 15, 14},
            {3, 3, 14, 13, 13, 16}
    };
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction dir : Direction.values()) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : NORTH_BOXES) {
                double[] p1 = rotate(dir, b[0], b[1], b[2]);
                double[] p2 = rotate(dir, b[3], b[4], b[5]);
                shape = Shapes.or(shape, Block.box(
                        Math.min(p1[0], p2[0]), Math.min(p1[1], p2[1]), Math.min(p1[2], p2[2]),
                        Math.max(p1[0], p2[0]), Math.max(p1[1], p2[1]), Math.max(p1[2], p2[2])));
            }
            SHAPES.put(dir, shape);
        }
    }

    // Gleiche Drehung wie im Blockstate (y/x-Rotation des north-Modells).
    private static double[] rotate(Direction dir, double x, double y, double z) {
        return switch (dir) {
            case NORTH -> new double[]{x, y, z};
            case SOUTH -> new double[]{16 - x, y, 16 - z};
            case EAST -> new double[]{16 - z, y, x};
            case WEST -> new double[]{z, y, 16 - x};
            case UP -> new double[]{x, 16 - z, y};
            case DOWN -> new double[]{x, z, 16 - y};
        };
    }

    public FlareBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Wie im Original: Front zeigt in Blickrichtung, Sneaken dreht um.
        Direction dir = context.getNearestLookingDirection();
        if (context.getPlayer() != null && context.getPlayer().isShiftKeyDown()) {
            dir = dir.getOpposite();
        }
        return defaultBlockState().setValue(FACING, dir);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    // ---- Block Entity (Create IBE)

    @Override
    public Class<FlareBlockEntity> getBlockEntityClass() {
        return FlareBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FlareBlockEntity> getBlockEntityType() {
        return ModBlockEntities.FLARE.get();
    }

    // ---- Redstone: Signalstaerke = Schubregler (0-15)

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide()) {
            withBlockEntityDo(level, pos, be -> be.setRedstonePower(level.getBestNeighborSignal(pos)));
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide()) {
            withBlockEntityDo(level, pos, be -> be.setRedstonePower(level.getBestNeighborSignal(pos)));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // ---- Treibstoff per Eimer einfuellen (Zusatz, im Original nur ueber Rohre)

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (FluidUtil.getFluidHandler(stack).isPresent()
                && FluidUtil.interactWithFluidHandler(player, hand, level, pos, null)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
