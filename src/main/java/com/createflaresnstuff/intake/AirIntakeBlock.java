/*
 * Based on the Air Intake from Create: The Factory Must Grow.
 * Copyright (c) 2026 DrMangoTea. Code licensed under the MIT NON-AI License
 * (see LICENSES/MIT-NON-AI-TFMG.txt). Modified for Create Flares n Stuff: no air output.
 */

package com.createflaresnstuff.intake;

import com.createflaresnstuff.registry.ModBlockEntities;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Lufteinlass. FACING zeigt auf die offene Seite, die Welle kommt hinten an.
 * Mehrere gleich ausgerichtete Einlaesse wachsen zu 2x2 bzw. 3x3 zusammen.
 * Schraubenschluessel auf die Rueckseite schaltet den Wellenanschluss an/aus, auf andere Seiten dreht ihn.
 * Erzeugt vorerst noch keine Luft.
 */
public class AirIntakeBlock extends DirectionalKineticBlock implements IBE<AirIntakeBlockEntity> {

    /** Teil eines grossen Einlasses: das Einzelgehaeuse wird dann nicht gezeichnet. */
    public static final BooleanProperty INVISIBLE = BooleanProperty.create("invisible");

    public AirIntakeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(INVISIBLE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(INVISIBLE);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        if (level.getBlockEntity(pos) instanceof AirIntakeBlockEntity be && !be.hasShaft) {
            return false;
        }
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (context.getClickedFace() == state.getValue(FACING).getOpposite()
                && level.getBlockEntity(pos) instanceof AirIntakeBlockEntity be) {
            if (!level.isClientSide) {
                be.toggleShaft();
            }
            IWrenchable.playRotateSound(level, pos);
            return InteractionResult.SUCCESS;
        }
        return super.onWrenched(state, context);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public Class<AirIntakeBlockEntity> getBlockEntityClass() {
        return AirIntakeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AirIntakeBlockEntity> getBlockEntityType() {
        return ModBlockEntities.AIR_INTAKE.get();
    }
}
