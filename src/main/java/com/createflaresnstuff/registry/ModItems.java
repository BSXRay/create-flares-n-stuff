package com.createflaresnstuff.registry;

import com.createflaresnstuff.CreateFlaresNStuff;
import net.minecraft.world.item.BlockItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CreateFlaresNStuff.MODID);

    public static final DeferredItem<BlockItem> FLARE = ITEMS.registerSimpleBlockItem("flare", ModBlocks.FLARE);

    private ModItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.addAlias(ModBlocks.LEGACY_THRUSTER_ID, FLARE.getId());
        ITEMS.register(modEventBus);
    }
}
