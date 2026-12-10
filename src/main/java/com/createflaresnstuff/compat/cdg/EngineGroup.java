package com.createflaresnstuff.compat.cdg;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.jesz.createdieselgenerators.CDGConfig;
import com.jesz.createdieselgenerators.content.diesel_engine.huge.HugeDieselEngineBlockEntity;
import com.jesz.createdieselgenerators.content.diesel_engine.normal.DieselEngineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Verbund aus Huge Diesel Engines, die sich mit einer Seite beruehren. Ein Verbund teilt sich Rohre
 * (Treibstoff, Luft, CO2) und Redstone: was an einer Engine anliegt, gilt fuer alle.
 * Nur laden, wenn Create Diesel Generators installiert ist.
 */
public final class EngineGroup {
    /** Obergrenze, damit riesige Engine-Felder nicht jeden Aufruf tausende Bloecke absuchen. */
    private static final int MAX_SIZE = 128;

    private EngineGroup() {
    }

    /** Alle mit {@code start} verbundenen Huge Diesel Engines, {@code start} zuerst. */
    public static List<HugeDieselEngineBlockEntity> collect(Level level, BlockPos start) {
        List<HugeDieselEngineBlockEntity> result = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty() && result.size() < MAX_SIZE) {
            BlockPos pos = queue.poll();
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof HugeDieselEngineBlockEntity engine)
                    || engine.isRemoved()) {
                continue;
            }
            result.add(engine);
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (visited.add(next)) {
                    queue.add(next);
                }
            }
        }
        return result;
    }

    public static int size(Level level, BlockPos start) {
        return collect(level, start).size();
    }

    // ------------------------------------------------------------ Redstone

    /**
     * Ersetzt die Redstone-Pruefung von CDG: An/Aus und (falls aktiviert) das analoge Signal
     * werden ueber alle Engines des Verbunds ermittelt und an alle verteilt.
     */
    public static void updateRedstone(Level level, BlockPos origin) {
        List<HugeDieselEngineBlockEntity> group = collect(level, origin);
        if (group.isEmpty()) {
            return;
        }
        boolean powered = false;
        int analog = 0;
        for (HugeDieselEngineBlockEntity engine : group) {
            BlockPos pos = engine.getBlockPos();
            powered |= level.hasNeighborSignal(pos);
            analog = Math.max(analog, level.getBestNeighborSignal(pos));
        }
        boolean analogControl = CDGConfig.ANALOG_SPEED_CONTROL.get();
        for (HugeDieselEngineBlockEntity engine : group) {
            BlockPos pos = engine.getBlockPos();
            BlockState state = engine.getBlockState();
            if (state.hasProperty(DieselEngineBlock.POWERED) && state.getValue(DieselEngineBlock.POWERED) != powered) {
                level.setBlock(pos, state.setValue(DieselEngineBlock.POWERED, powered), Block.UPDATE_ALL);
            }
            if (analogControl && engine.analogSignal != analog) {
                engine.setAnalogSignal(analog);
                engine.setSignalChanged(true);
            }
        }
    }

    // ------------------------------------------------------------ Fluids

    /** Menge in ein einzelnes Mitglied fuellen oder daraus abziehen; liefert die tatsaechlich bewegte Menge. */
    @FunctionalInterface
    public interface Transfer {
        int apply(BlockEntity engine, int amount, FluidAction action);
    }

    /**
     * Verteilt {@code amount} moeglichst gleichmaessig auf alle Mitglieder: wer weniger aufnehmen bzw. abgeben kann,
     * bekommt seinen Teil, der Rest geht an die anderen.
     */
    public static int spread(List<? extends BlockEntity> members, int amount, FluidAction action, Transfer transfer) {
        if (amount <= 0 || members.isEmpty()) {
            return 0;
        }
        int n = members.size();
        int[] possible = new int[n];
        long total = 0;
        for (int i = 0; i < n; i++) {
            possible[i] = Math.max(0, transfer.apply(members.get(i), amount, FluidAction.SIMULATE));
            total += possible[i];
        }
        int target = (int) Math.min(amount, total);
        if (target <= 0 || action.simulate()) {
            return target;
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (possible[i] > 0) {
                order.add(i);
            }
        }
        order.sort(Comparator.comparingInt(i -> possible[i]));
        int remaining = target;
        int left = order.size();
        for (int i : order) {
            if (remaining <= 0) {
                break;
            }
            int share = (remaining + left - 1) / left;
            int moved = transfer.apply(members.get(i), Math.min(possible[i], share), FluidAction.EXECUTE);
            remaining -= Math.max(0, moved);
            left--;
        }
        return target - remaining;
    }
}
