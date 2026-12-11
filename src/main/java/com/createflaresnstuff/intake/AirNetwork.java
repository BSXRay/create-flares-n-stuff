package com.createflaresnstuff.intake;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Wertet das Rohrnetz rund um einen Air Intake aus: alle ueber Rohre und Pumpen verbundenen Air Intakes
 * und Luftverbraucher (inklusive ganzer Engine-Verbuende). Laeuft nur auf dem Server, alle paar Ticks.
 */
public final class AirNetwork {
    private static final int MAX_PIPES = 4096;

    private AirNetwork() {
    }

    public record Stats(int intakes, int consumers, float production, float demand, float drawn) {
        public static final Stats EMPTY = new Stats(1, 0, 0, 0, 0);
    }

    public static Stats scan(AirIntakeBlockEntity origin) {
        Level level = origin.getLevel();
        if (level == null) {
            return Stats.EMPTY;
        }
        Set<AirIntakeBlockEntity> intakes = new LinkedHashSet<>();
        Set<BlockEntity> consumers = new LinkedHashSet<>();
        Set<BlockPos> visitedPipes = new HashSet<>();
        ArrayDeque<BlockPos> pipes = new ArrayDeque<>();

        ArrayDeque<AirIntakeBlockEntity> newIntakes = new ArrayDeque<>();
        addIntake(origin.owner(), intakes, newIntakes);

        while (!newIntakes.isEmpty() || !pipes.isEmpty()) {
            if (visitedPipes.size() > MAX_PIPES) {
                break;
            }
            if (!newIntakes.isEmpty()) {
                AirIntakeBlockEntity intake = newIntakes.poll();
                for (AirIntakeBlockEntity block : intake.allBlocks()) {
                    for (Direction direction : Direction.values()) {
                        visit(level, block.getBlockPos().relative(direction), direction.getOpposite(),
                                visitedPipes, pipes, intakes, newIntakes, consumers);
                    }
                }
                continue;
            }
            BlockPos pos = pipes.poll();
            FluidTransportBehaviour pipe = FluidPropagator.getPipe(level, pos);
            if (pipe == null) {
                continue;
            }
            for (Direction direction : FluidPropagator.getPipeConnections(level.getBlockState(pos), pipe)) {
                visit(level, pos.relative(direction), direction.getOpposite(),
                        visitedPipes, pipes, intakes, newIntakes, consumers);
            }
        }

        float production = 0;
        float drawn = 0;
        for (AirIntakeBlockEntity intake : intakes) {
            production += (float) intake.getProduction();
            drawn += intake.getConsumption();
        }
        float demand = 0;
        for (BlockEntity consumer : consumers) {
            if (consumer instanceof AirConsumer air) {
                demand += air.cfns$airDemand();
            }
        }
        return new Stats(intakes.size(), consumers.size(), production, demand, drawn);
    }

    private static void visit(Level level, BlockPos pos, Direction fromSide, Set<BlockPos> visitedPipes,
            ArrayDeque<BlockPos> pipes, Set<AirIntakeBlockEntity> intakes, ArrayDeque<AirIntakeBlockEntity> newIntakes,
            Set<BlockEntity> consumers) {
        if (!level.isLoaded(pos)) {
            return;
        }
        FluidTransportBehaviour pipe = FluidPropagator.getPipe(level, pos);
        if (pipe != null) {
            if (FluidPropagator.getPipeConnections(level.getBlockState(pos), pipe).contains(fromSide)
                    && visitedPipes.add(pos)) {
                pipes.add(pos);
            }
            return;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof AirIntakeBlockEntity intake) {
            addIntake(intake.owner(), intakes, newIntakes);
        } else if (be instanceof AirConsumer consumer) {
            consumers.addAll(consumer.cfns$airGroup());
        }
    }

    private static void addIntake(AirIntakeBlockEntity owner, Set<AirIntakeBlockEntity> intakes,
            ArrayDeque<AirIntakeBlockEntity> newIntakes) {
        if (intakes.add(owner)) {
            newIntakes.add(owner);
        }
    }
}
