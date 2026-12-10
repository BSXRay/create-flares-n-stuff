package com.createflaresnstuff.registry;

import com.createflaresnstuff.CreateFlaresNStuff;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Eigene Fluide: Kohlenstoffdioxid und Luft, Gase, die nur in Tanks und Rohren existieren. */
public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, CreateFlaresNStuff.MODID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, CreateFlaresNStuff.MODID);

    public static final ResourceLocation CARBON_DIOXIDE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateFlaresNStuff.MODID, "fluid/carbon_dioxide");

    public static final DeferredHolder<FluidType, FluidType> CARBON_DIOXIDE_TYPE = FLUID_TYPES.register("carbon_dioxide",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid." + CreateFlaresNStuff.MODID + ".carbon_dioxide")
                    .density(-1000)
                    .viscosity(200)
                    .temperature(300)
                    .canDrown(false)
                    .canSwim(false)
                    .canPushEntity(false)
                    .canExtinguish(false)
                    .canHydrate(false)
                    .canConvertToSource(false)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> CARBON_DIOXIDE =
            FLUIDS.register("carbon_dioxide", () -> new BaseFlowingFluid.Source(ModFluids.carbonDioxideProperties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING_CARBON_DIOXIDE =
            FLUIDS.register("flowing_carbon_dioxide", () -> new BaseFlowingFluid.Flowing(ModFluids.carbonDioxideProperties()));

    /**
     * Eimer nur zum Befuellen von Tanks (z.B. Creative Fluid Tank). Gas laesst sich nicht in der Welt ausschuetten.
     */
    public static final DeferredItem<BucketItem> CARBON_DIOXIDE_BUCKET = ModItems.ITEMS.register("carbon_dioxide_bucket",
            () -> new GasBucketItem(CARBON_DIOXIDE.get(), new Item.Properties()
                    .craftRemainder(Items.BUCKET)
                    .stacksTo(1)));

    public static final ResourceLocation AIR_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateFlaresNStuff.MODID, "fluid/air");

    public static final DeferredHolder<FluidType, FluidType> AIR_TYPE = FLUID_TYPES.register("air",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid." + CreateFlaresNStuff.MODID + ".air")
                    .density(-100)
                    .viscosity(100)
                    .temperature(300)
                    .canDrown(false)
                    .canSwim(false)
                    .canPushEntity(false)
                    .canExtinguish(false)
                    .canHydrate(false)
                    .canConvertToSource(false)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> AIR =
            FLUIDS.register("air", () -> new BaseFlowingFluid.Source(ModFluids.airProperties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING_AIR =
            FLUIDS.register("flowing_air", () -> new BaseFlowingFluid.Flowing(ModFluids.airProperties()));

    public static final DeferredItem<BucketItem> AIR_BUCKET = ModItems.ITEMS.register("air_bucket",
            () -> new GasBucketItem(AIR.get(), new Item.Properties()
                    .craftRemainder(Items.BUCKET)
                    .stacksTo(1)));

    private static BaseFlowingFluid.Properties airProperties() {
        return new BaseFlowingFluid.Properties(AIR_TYPE, AIR, FLOWING_AIR)
                .bucket(AIR_BUCKET)
                .slopeFindDistance(2)
                .levelDecreasePerBlock(2)
                .tickRate(10);
    }

    private static BaseFlowingFluid.Properties carbonDioxideProperties() {
        return new BaseFlowingFluid.Properties(CARBON_DIOXIDE_TYPE, CARBON_DIOXIDE, FLOWING_CARBON_DIOXIDE)
                .bucket(CARBON_DIOXIDE_BUCKET)
                .slopeFindDistance(2)
                .levelDecreasePerBlock(2)
                .tickRate(10);
    }

    /** Eimer, der sein Gas nie in die Welt setzt; Tanks fuellen funktioniert ueber die Fluid-Capability. */
    private static final class GasBucketItem extends BucketItem {
        GasBucketItem(Fluid fluid, Item.Properties properties) {
            super(fluid, properties);
        }

        @Override
        public boolean emptyContents(@Nullable Player player, Level level, BlockPos pos, @Nullable BlockHitResult result,
                                     @Nullable ItemStack container) {
            return false;
        }
    }

    private ModFluids() {
    }

    public static void register(IEventBus modEventBus) {
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
    }

    /** Nur clientseitig aufrufen. */
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return CARBON_DIOXIDE_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return CARBON_DIOXIDE_TEXTURE;
            }
        }, CARBON_DIOXIDE_TYPE.get());
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return AIR_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return AIR_TEXTURE;
            }
        }, AIR_TYPE.get());
    }
}
