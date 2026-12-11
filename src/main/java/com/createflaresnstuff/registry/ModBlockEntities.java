package com.createflaresnstuff.registry;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.exhaust.ExhaustBlockEntity;
import com.createflaresnstuff.flare.FlareBlockEntity;
import com.createflaresnstuff.intake.AirIntakeBlockEntity;
import com.createflaresnstuff.pump.IndustrialPumpBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CreateFlaresNStuff.MODID);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlareBlockEntity>> FLARE =
            BLOCK_ENTITIES.register("flare", () -> BlockEntityType.Builder
                    .of(FlareBlockEntity::new, ModBlocks.FLARE.get())
                    .build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExhaustBlockEntity>> EXHAUST =
            BLOCK_ENTITIES.register("exhaust", () -> BlockEntityType.Builder
                    .of(ExhaustBlockEntity::new, ModBlocks.EXHAUST.get())
                    .build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IndustrialPumpBlockEntity>> INDUSTRIAL_PUMP =
            BLOCK_ENTITIES.register("industrial_pump", () -> BlockEntityType.Builder
                    .<IndustrialPumpBlockEntity>of((pos, state) -> new IndustrialPumpBlockEntity(ModBlockEntities.INDUSTRIAL_PUMP.get(), pos, state),
                            ModBlocks.INDUSTRIAL_PUMP.get())
                    .build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AirIntakeBlockEntity>> AIR_INTAKE =
            BLOCK_ENTITIES.register("air_intake", () -> BlockEntityType.Builder
                    .<AirIntakeBlockEntity>of((pos, state) -> new AirIntakeBlockEntity(ModBlockEntities.AIR_INTAKE.get(), pos, state),
                            ModBlocks.AIR_INTAKE.get())
                    .build(null));

    private ModBlockEntities() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITIES.addAlias(ModBlocks.LEGACY_THRUSTER_ID, FLARE.getId());
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(ModBlockEntities::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FLARE.get(),
                (be, side) -> be.getFluidHandler(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, EXHAUST.get(),
                (be, side) -> be.getFluidHandler(side));
        // NeoForge gibt nur exakt BucketItem eine Fluid-Capability; die Gas-Eimer sind eine Unterklasse.
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, ctx) -> new FluidBucketWrapper(stack),
                ModFluids.CARBON_DIOXIDE_BUCKET.get(), ModFluids.AIR_BUCKET.get());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, AIR_INTAKE.get(),
                (be, side) -> be.getFluidHandler());
    }
}
