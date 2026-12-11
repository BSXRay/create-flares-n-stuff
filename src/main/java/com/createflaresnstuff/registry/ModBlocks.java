package com.createflaresnstuff.registry;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.block.ExhaustBlock;
import com.createflaresnstuff.block.FlareBlock;
import com.createflaresnstuff.intake.AirIntakeBlock;
import com.createflaresnstuff.pump.IndustrialPumpBlock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CreateFlaresNStuff.MODID);

    public static final DeferredBlock<FlareBlock> FLARE = BLOCKS.register("flare",
            () -> new FlareBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .strength(5.5f, 4.0f)
                    .lightLevel(state -> state.getValue(FlareBlock.LIT) ? 15 : 0)
                    .noOcclusion()));

    public static final DeferredBlock<ExhaustBlock> EXHAUST = BLOCKS.register("exhaust",
            () -> new ExhaustBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .strength(3.0f, 4.0f)
                    .noOcclusion()));

    public static final DeferredBlock<IndustrialPumpBlock> INDUSTRIAL_PUMP = BLOCKS.register("industrial_pump",
            () -> new IndustrialPumpBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .strength(3.0f, 6.0f)
                    .noOcclusion()));
    public static final DeferredBlock<AirIntakeBlock> AIR_INTAKE = BLOCKS.register("air_intake",
            () -> new AirIntakeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .strength(3.0f, 6.0f)
                    .noOcclusion()));

    /** Alte ID aus der Thruster-Zeit, damit bereits gesetzte Bloecke in Welten erhalten bleiben. */
    public static final ResourceLocation LEGACY_THRUSTER_ID = ResourceLocation.fromNamespaceAndPath(CreateFlaresNStuff.MODID, "thruster");

    private ModBlocks() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.addAlias(LEGACY_THRUSTER_ID, FLARE.getId());
        BLOCKS.register(modEventBus);
    }
}
