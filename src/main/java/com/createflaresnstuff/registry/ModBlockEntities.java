package com.createflaresnstuff.registry;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.exhaust.ExhaustBlockEntity;
import com.createflaresnstuff.flare.FlareBlockEntity;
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
        // NeoForge gibt nur exakt BucketItem eine Fluid-Capability; der CO2-Eimer ist eine Unterklasse.
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, ctx) -> new FluidBucketWrapper(stack),
                ModFluids.CARBON_DIOXIDE_BUCKET.get());
    }
}
