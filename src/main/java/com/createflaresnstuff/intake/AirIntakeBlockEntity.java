/*
 * Based on the Air Intake from Create: The Factory Must Grow.
 * Copyright (c) 2026 DrMangoTea. Code licensed under the MIT NON-AI License
 * (see LICENSES/MIT-NON-AI-TFMG.txt). Modified for Create Flares n Stuff: own air tank, config-driven output.
 */

package com.createflaresnstuff.intake;

import static com.createflaresnstuff.intake.AirIntakeBlock.INVISIBLE;
import static com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.config.FlareConfig;
import com.createflaresnstuff.registry.ModFluids;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Lufteinlass. Der Block unten links (aus Blickrichtung) wird zum Controller, wenn 2x2 bzw. 3x3 gleich
 * ausgerichtete Einlaesse beieinander stehen; er zeichnet dann das grosse Gehaeuse und das grosse Rad.
 * Der Controller dreht so schnell wie die schnellste angeschlossene Welle des Verbunds.
 * Er sammelt Luft in seinem Tank, je nach Groesse und Drehzahl; jeder Block des Verbunds gibt sie an Rohre ab.
 */
public class AirIntakeBlockEntity extends KineticBlockEntity {
    int diameter = 1;
    boolean isController = false;
    boolean isUsedByController = false;
    public boolean hasShaft = true;
    public BlockPos controller;
    public final List<AirIntakeBlockEntity> blockEntities = new ArrayList<>();
    public float maxShaftSpeed = 0;

    private static final int SYNC_INTERVAL = 10;
    private int air;
    private float airRemainder;
    private int syncTimer;
    private int lastSyncedAir = -1;
    /** Seit dem letzten Sync abgepumpte Luft und daraus der Gesamtverbrauch aller Abnehmer in mB/t. */
    private int drainedSinceSync;
    private float consumption;
    private float lastSyncedConsumption = -1;
    private final IFluidHandler fluidHandler = new AirOutput();
    /** Auswertung des Rohrnetzes (nur beim Tank-Besitzer gefuellt, alle NETWORK_INTERVAL Ticks). */
    private static final int NETWORK_INTERVAL = 20;
    private int networkTimer;
    private AirNetwork.Stats network = AirNetwork.Stats.EMPTY;

    public AirIntakeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Wellenanschluss hinten an/aus (Schraubenschluessel auf die Rueckseite). */
    public void toggleShaft() {
        hasShaft = !hasShaft;
        if (!hasShaft) {
            if (hasNetwork()) {
                getOrCreateNetwork().remove(this);
            }
            detachKinetics();
            removeSource();
            setSpeed(0);
        } else {
            attachKinetics();
        }
        notifyUpdate();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }

        if (isUsedByController) {
            blockEntities.clear();
        }

        // Einzelgehaeuse ausblenden, solange der Block Teil eines grossen Einlasses ist
        boolean shouldBeInvisible = isController || isUsedByController;
        if (!level.isClientSide && getBlockState().getValue(INVISIBLE) != shouldBeInvisible) {
            level.setBlock(getBlockPos(), getBlockState().setValue(INVISIBLE, shouldBeInvisible), 2);
        }

        if (controller == null) {
            controller = getBlockPos();
        }

        diameter = getPossibleDiameter();

        if (controller.equals(getBlockPos())) {
            isUsedByController = false;
        } else {
            isUsedByController = true;
            isController = false;
        }
        if (diameter == 1) {
            isController = false;
        }

        // Controller noch gueltig?
        if (!(level.getBlockEntity(controller) instanceof AirIntakeBlockEntity intakeController)) {
            isUsedByController = false;
            controller = getBlockPos();
        } else {
            if (!intakeController.isController) {
                isUsedByController = false;
            }
            if (intakeController.diameter == 2) {
                BlockPos d = getBlockPos().subtract(controller);
                if (Math.abs(d.getX()) > 1 || Math.abs(d.getY()) > 1 || Math.abs(d.getZ()) > 1) {
                    isUsedByController = false;
                    controller = getBlockPos();
                }
            } else if (intakeController.diameter == 1) {
                isUsedByController = false;
                controller = getBlockPos();
            }
        }

        // Schnellste Welle im Verbund bestimmt die Drehzahl des grossen Rads
        maxShaftSpeed = Math.abs(getSpeed());
        if (diameter > 1) {
            for (AirIntakeBlockEntity be : blockEntities) {
                maxShaftSpeed = Math.max(maxShaftSpeed, Math.abs(be.getSpeed()));
            }
        }

        if (!level.isClientSide) {
            produceAir();
        }
    }

    /** Der Block, der Tank und Produktion fuehrt: der Controller oder dieser selbst. */
    AirIntakeBlockEntity owner() {
        if (isUsedByController && controller != null && level != null
                && level.getBlockEntity(controller) instanceof AirIntakeBlockEntity intake && intake.isController) {
            return intake;
        }
        return this;
    }

    /** Alle Bloecke dieses Intakes (bei 2x2/3x3 alle Teile), an denen Rohre haengen koennen. */
    java.util.Collection<AirIntakeBlockEntity> allBlocks() {
        java.util.Set<AirIntakeBlockEntity> blocks = new java.util.LinkedHashSet<>();
        blocks.add(this);
        if (isController) {
            for (AirIntakeBlockEntity be : blockEntities) {
                if (!be.isRemoved()) {
                    blocks.add(be);
                }
            }
        }
        return blocks;
    }

    /** Tatsaechlich abgepumpte Luft in mB/t (Mittel ueber die letzten Ticks). */
    public float getConsumption() {
        return consumption;
    }

    public IFluidHandler getFluidHandler() {
        return fluidHandler;
    }

    public int getAirCapacity() {
        return FlareConfig.airIntakeTankCapacityMb() * diameter * diameter;
    }

    /** Luft in mB/t: Konfigwert der Groesse, linear mit der Drehzahl (bezogen auf 256 RPM). */
    public double getProduction() {
        if (isUsedByController) {
            return 0;
        }
        return FlareConfig.airIntakeMbPerTickAt256Rpm(diameter) * maxShaftSpeed / 256.0;
    }

    private void produceAir() {
        int capacity = getAirCapacity();
        if (air > capacity) {
            air = capacity;
        }
        double perTick = getProduction();
        if (perTick > 0 && air < capacity) {
            float produced = airRemainder + (float) perTick;
            int whole = (int) produced;
            airRemainder = produced - whole;
            air = Math.min(capacity, air + whole);
            setChanged();
        } else if (air >= capacity) {
            airRemainder = 0;
        }
        boolean networkChanged = false;
        if (!isUsedByController && ++networkTimer >= NETWORK_INTERVAL) {
            networkTimer = 0;
            AirNetwork.Stats stats = AirNetwork.scan(this);
            networkChanged = !stats.equals(network);
            network = stats;
        }
        if (networkChanged) {
            sendData();
        }
        if (++syncTimer >= SYNC_INTERVAL) {
            syncTimer = 0;
            consumption = drainedSinceSync / (float) SYNC_INTERVAL;
            drainedSinceSync = 0;
            if (air != lastSyncedAir || Math.abs(consumption - lastSyncedConsumption) > 0.05f) {
                lastSyncedAir = air;
                lastSyncedConsumption = consumption;
                sendData();
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        AirIntakeBlockEntity owner = owner();
        CreateLang.builder().add(Component.translatable(CreateFlaresNStuff.MODID + ".gui.goggles.title.air_intake_stats"))
                .forGoggles(tooltip);
        double production = owner.getProduction();
        line(tooltip, "air_intake.production", production, production > 0 ? ChatFormatting.AQUA : ChatFormatting.RED);
        line(tooltip, "air_intake.consumption", owner.consumption, ChatFormatting.AQUA);

        AirNetwork.Stats net = owner.network;
        CreateLang.builder()
                .add(Component.translatable(CreateFlaresNStuff.MODID + ".gui.goggles.air_intake.network",
                        net.intakes(), net.consumers()))
                .style(ChatFormatting.WHITE)
                .forGoggles(tooltip);
        line(tooltip, "air_intake.network_output", net.production(), ChatFormatting.AQUA);
        line(tooltip, "air_intake.network_demand", net.demand(),
                net.demand() > net.production() + 0.05f ? ChatFormatting.GOLD : ChatFormatting.AQUA);
        line(tooltip, "air_intake.network_drawn", net.drawn(), ChatFormatting.AQUA);
        if (net.consumers() > 0 && net.demand() > net.production() + 0.05f) {
            hint(tooltip, "air_intake.hint_not_enough", ChatFormatting.RED);
        } else if (net.consumers() > 0 && net.drawn() + 1 < Math.min(net.demand(), net.production()) * 0.9f) {
            hint(tooltip, "air_intake.hint_pipes", ChatFormatting.GOLD);
        }
        CreateLang.builder().add(Component.translatable("fluid." + CreateFlaresNStuff.MODID + ".air"))
                .style(ChatFormatting.WHITE).forGoggles(tooltip);
        CreateLang.builder()
                .add(Component.literal("  "))
                .add(Component.literal(Integer.toString(owner.air)).withStyle(ChatFormatting.AQUA))
                .add(Component.literal(" / ").withStyle(ChatFormatting.GRAY))
                .add(Component.literal(Integer.toString(owner.getAirCapacity())).withStyle(ChatFormatting.AQUA))
                .add(Component.literal(" mB").withStyle(ChatFormatting.GRAY))
                .forGoggles(tooltip);
        return true;
    }

    private static void line(List<Component> tooltip, String key, double value, ChatFormatting color) {
        CreateLang.builder()
                .add(Component.literal("  "))
                .add(Component.translatable(CreateFlaresNStuff.MODID + ".gui.goggles." + key).withStyle(ChatFormatting.GRAY))
                .add(Component.literal(" " + String.format(Locale.ROOT, "%.1f", value) + " mB/t").withStyle(color))
                .forGoggles(tooltip);
    }

    private static void hint(List<Component> tooltip, String key, ChatFormatting color) {
        CreateLang.builder()
                .add(Component.literal("  "))
                .add(Component.translatable(CreateFlaresNStuff.MODID + ".gui.goggles." + key).withStyle(color))
                .forGoggles(tooltip);
    }

    /** Nur Abpumpen; leitet immer an den aktuellen Tank-Besitzer weiter, damit gecachte Capabilities gueltig bleiben. */
    private class AirOutput implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            int stored = owner().air;
            return stored <= 0 ? FluidStack.EMPTY : new FluidStack(ModFluids.AIR.get(), stored);
        }

        @Override
        public int getTankCapacity(int tank) {
            return owner().getAirCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return false;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !resource.is(ModFluids.AIR.get())) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            AirIntakeBlockEntity owner = owner();
            int amount = Math.min(owner.air, maxDrain);
            if (amount <= 0) {
                return FluidStack.EMPTY;
            }
            if (action.execute()) {
                owner.air -= amount;
                owner.drainedSinceSync += amount;
                owner.setChanged();
            }
            return new FluidStack(ModFluids.AIR.get(), amount);
        }
    }

    public void setController(BlockPos controllerPos) {
        controller = controllerPos;
    }

    /** Positionen eines size x size Rasters ab diesem Block, quer zur Blickrichtung. */
    private List<BlockPos> grid(int size) {
        Direction facing = getBlockState().getValue(FACING);
        List<BlockPos> result = new ArrayList<>();
        BlockPos checked = getBlockPos();
        for (int a = 0; a < size; a++) {
            for (int b = 0; b < size; b++) {
                result.add(checked);
                checked = facing.getAxis().isHorizontal() ? checked.above() : checked.east();
            }
            if (facing.getAxis().isHorizontal()) {
                checked = checked.below(size).relative(facing.getClockWise());
            } else {
                checked = checked.west(size).south();
            }
        }
        return result;
    }

    public int getPossibleDiameter() {
        if (level == null) {
            return 0;
        }
        if (controller != null && !controller.equals(getBlockPos())) {
            return 1;
        }
        Direction facing = getBlockState().getValue(FACING);

        List<BlockPos> large = grid(3);
        boolean canBeLarge = true;
        for (BlockPos pos : large) {
            if (!(level.getBlockEntity(pos) instanceof AirIntakeBlockEntity intake)
                    || intake.getBlockState().getValue(FACING) != facing) {
                canBeLarge = false;
                break;
            }
        }

        List<BlockPos> medium = grid(2);
        boolean canBeMedium = true;
        for (BlockPos pos : medium) {
            if (!(level.getBlockEntity(pos) instanceof AirIntakeBlockEntity intake)
                    || (!pos.equals(getBlockPos()) && intake.isController)
                    || intake.getBlockState().getValue(FACING) != facing) {
                canBeMedium = false;
                break;
            }
        }

        if (canBeLarge) {
            blockEntities.clear();
            for (BlockPos pos : large) {
                if (level.getBlockEntity(pos) instanceof AirIntakeBlockEntity intake) {
                    if (!pos.equals(getBlockPos())) {
                        intake.isUsedByController = true;
                        intake.isController = false;
                    }
                    intake.setController(getBlockPos());
                    blockEntities.add(intake);
                }
            }
            controller = getBlockPos();
            isController = true;
            return 3;
        }
        if (canBeMedium) {
            blockEntities.clear();
            for (BlockPos pos : medium) {
                if (level.getBlockEntity(pos) instanceof AirIntakeBlockEntity intake) {
                    if (intake.isUsedByController && !Objects.equals(intake.controller, getBlockPos())
                            && !pos.equals(getBlockPos())) {
                        controller = getBlockPos();
                        isController = false;
                        return 1;
                    }
                    intake.setController(getBlockPos());
                    blockEntities.add(intake);
                }
            }
            controller = getBlockPos();
            isController = true;
            return 2;
        }
        controller = getBlockPos();
        isController = false;
        return 1;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(getBlockPos()).inflate(3);
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        diameter = Math.max(1, compound.getInt("Diameter"));
        isController = compound.getBoolean("IsController");
        isUsedByController = compound.getBoolean("IsUsed");
        hasShaft = !compound.contains("HasShaft") || compound.getBoolean("HasShaft");
        controller = NbtUtils.readBlockPos(compound, "Controller").orElse(null);
        maxShaftSpeed = compound.getFloat("MaxShaftSpeed");
        air = compound.getInt("Air");
        airRemainder = compound.getFloat("AirRemainder");
        consumption = compound.getFloat("AirConsumption");
        if (clientPacket) {
            network = new AirNetwork.Stats(compound.getInt("NetIntakes"), compound.getInt("NetConsumers"),
                    compound.getFloat("NetProduction"), compound.getFloat("NetDemand"), compound.getFloat("NetDrawn"));
        }
    }

    @Override
    public void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        compound.putInt("Diameter", diameter);
        compound.putBoolean("IsController", isController);
        compound.putBoolean("IsUsed", isUsedByController);
        compound.putBoolean("HasShaft", hasShaft);
        if (controller != null) {
            compound.put("Controller", NbtUtils.writeBlockPos(controller));
        }
        compound.putFloat("MaxShaftSpeed", maxShaftSpeed);
        compound.putInt("Air", air);
        compound.putFloat("AirRemainder", airRemainder);
        compound.putFloat("AirConsumption", consumption);
        if (clientPacket) {
            compound.putInt("NetIntakes", network.intakes());
            compound.putInt("NetConsumers", network.consumers());
            compound.putFloat("NetProduction", network.production());
            compound.putFloat("NetDemand", network.demand());
            compound.putFloat("NetDrawn", network.drawn());
        }
    }
}
