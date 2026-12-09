package com.createflaresnstuff.registry;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.flare.FlareBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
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
    }
}
