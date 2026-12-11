package com.createflaresnstuff.registry;

import com.createflaresnstuff.CreateFlaresNStuff;
import net.minecraft.world.item.BlockItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CreateFlaresNStuff.MODID);

    public static final DeferredItem<BlockItem> FLARE = ITEMS.registerSimpleBlockItem("flare", ModBlocks.FLARE);
    public static final DeferredItem<BlockItem> AIR_INTAKE = ITEMS.registerSimpleBlockItem("air_intake", ModBlocks.AIR_INTAKE);
    public static final DeferredItem<BlockItem> INDUSTRIAL_PUMP = ITEMS.registerSimpleBlockItem("industrial_pump", ModBlocks.INDUSTRIAL_PUMP);
    public static final DeferredItem<BlockItem> EXHAUST = ITEMS.registerSimpleBlockItem("exhaust", ModBlocks.EXHAUST);

    private ModItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.addAlias(ModBlocks.LEGACY_THRUSTER_ID, FLARE.getId());
        ITEMS.register(modEventBus);
    }
}
