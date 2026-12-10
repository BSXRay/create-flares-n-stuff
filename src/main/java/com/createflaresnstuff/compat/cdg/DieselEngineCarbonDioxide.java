package com.createflaresnstuff.compat.cdg;

import java.util.List;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.config.FlareConfig;
import com.createflaresnstuff.registry.ModFluids;
import com.mojang.serialization.Codec;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Create Diesel Generators: Huge Diesel Engines erzeugen beim Verbrennen Kohlenstoffdioxid.
 * Es kann auf jeder Seite ausser der Wellenseite mit Create-Rohren abgepumpt werden.
 * Die Menge haengt von der Last (SU) ab; Engine-Zustand und Last liefert HugeDieselEngineMixin.
 * Ueber dieselben Seiten wird auch Luft hineingepumpt (siehe {@link DieselEngineAir}).
 */
public final class DieselEngineCarbonDioxide {
    public static final String MOD_ID = "createdieselgenerators";
    /** Ab welchem Fuellstand eine wegen vollem Speicher gestoppte Engine wieder anlaeuft. */
    private static final double RESUME_FRACTION = 0.9;
    private static final ResourceLocation HUGE_ENGINE_BE_ID =
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "huge_diesel_engine_block_entity");

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, CreateFlaresNStuff.MODID);

    /** Gespeichertes CO2 in mB pro Engine. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> STORED_CO2 =
            ATTACHMENTS.register("diesel_engine_co2", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());
    /** Bruchteile von mB, die noch nicht als ganzes mB gutgeschrieben wurden. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> CO2_REMAINDER =
            ATTACHMENTS.register("diesel_engine_co2_remainder", () -> AttachmentType.builder(() -> 0.0f).serialize(Codec.FLOAT).build());

    private DieselEngineCarbonDioxide() {
    }

    public static boolean isModLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
        DieselEngineAir.register(modEventBus);
        if (isModLoaded()) {
            // HIGH: vor dem eigenen Handler von CDG registrieren, damit unser kombinierter Handler auf den
            // Seitenflaechen Vorrang hat (bei mehreren Providern gewinnt der erste, der nicht null liefert).
            modEventBus.addListener(EventPriority.HIGH, DieselEngineCarbonDioxide::registerCapabilities);
        }
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.get(HUGE_ENGINE_BE_ID);
        if (type == null) {
            CreateFlaresNStuff.LOGGER.warn("Huge Diesel Engine block entity {} not found, no carbon dioxide output", HUGE_ENGINE_BE_ID);
            return;
        }
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, castType(type), DieselEngineCarbonDioxide::getEngineHandler);
    }

    @SuppressWarnings("unchecked")
    private static BlockEntityType<BlockEntity> castType(BlockEntityType<?> type) {
        return (BlockEntityType<BlockEntity>) type;
    }

    /**
     * Alle Seiten ausser der Wellenseite nehmen Rohre an, fuer den ganzen Engine-Verbund.
     * Treibstoff und Luft gehen rein, CO2 kommt raus.
     */
    @Nullable
    private static IFluidHandler getEngineHandler(BlockEntity engine, @Nullable Direction side) {
        if (side == null) {
            return null;
        }
        Direction shaftSide = getShaftSide(engine.getBlockState());
        if (shaftSide == null || side == shaftSide) {
            return null;
        }
        return CdgEngineAccess.fuelTank(engine) == null ? null : new EngineHandler(engine);
    }

    /** Die Huge Diesel Engine zeigt mit FACING auf ihre Welle. */
    @Nullable
    private static Direction getShaftSide(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof DirectionProperty directionProperty && property.getName().equals("facing")) {
                return state.getValue(directionProperty);
            }
        }
        return state.hasProperty(BlockStateProperties.FACING) ? state.getValue(BlockStateProperties.FACING) : null;
    }

    public static boolean isEnabled() {
        return FlareConfig.dieselEnginesProduceCarbonDioxide();
    }

    public static int getStored(BlockEntity engine) {
        return engine.getData(STORED_CO2);
    }

    public static int getCapacity() {
        return FlareConfig.dieselCo2TankCapacityMb();
    }

    /**
     * Ob die Engine wegen vollem CO2-Speicher stehen bleibt. Sie stoppt bei 100 % und laeuft erst
     * unter {@link #RESUME_FRACTION} wieder an, damit sie bei langsamem Abpumpen nicht jeden Tick an- und ausgeht.
     */
    public static boolean updateBlocked(BlockEntity engine, boolean blocked) {
        if (!isEnabled()) {
            return false;
        }
        int stored = getStored(engine);
        int capacity = getCapacity();
        if (stored >= capacity) {
            return true;
        }
        return blocked && stored > capacity * RESUME_FRACTION;
    }


    /** Zeile "  <label> x.x mB/t" fuer Goggle-Tooltips. */
    public static void addRateLine(List<Component> tooltip, String labelKey, double rate) {
        CreateLang.builder()
                .add(Component.literal("  "))
                .add(Component.translatable(labelKey).withStyle(ChatFormatting.GRAY))
                .add(Component.literal(" " + String.format(java.util.Locale.ROOT, "%.1f", rate) + " mB/t")
                        .withStyle(ChatFormatting.AQUA))
                .forGoggles(tooltip);
    }

    /** CO2 in mB/t: zwischen Leerlauf- und Volllastwert je nach Last, mal Drosselklappe. */
    public static double perTick(float load, float throttle) {
        double idle = FlareConfig.dieselCo2IdleMbPerTick();
        double full = FlareConfig.dieselCo2FullLoadMbPerTick();
        return (idle + (full - idle) * Math.clamp(load, 0.0f, 1.0f)) * Math.clamp(throttle, 0.0f, 1.0f);
    }

    public static void addTooltip(List<Component> tooltip, int stored, int capacity, boolean blocked, double rate) {
        CreateLang.builder().add(Component.translatable("fluid." + CreateFlaresNStuff.MODID + ".carbon_dioxide"))
                .style(ChatFormatting.WHITE).forGoggles(tooltip);
        CreateLang.builder()
                .add(Component.literal("  "))
                .add(Component.literal(Integer.toString(stored)).withStyle(blocked ? ChatFormatting.RED : ChatFormatting.AQUA))
                .add(Component.literal(" / ").withStyle(ChatFormatting.GRAY))
                .add(Component.literal(Integer.toString(capacity)).withStyle(ChatFormatting.AQUA))
                .add(Component.literal(" mB").withStyle(ChatFormatting.GRAY))
                .forGoggles(tooltip);
        addRateLine(tooltip, CreateFlaresNStuff.MODID + ".gui.goggles.diesel_engine.co2_output", rate);
        if (blocked) {
            CreateLang.builder()
                    .add(Component.literal("  "))
                    .add(Component.translatable("create_flares_n_stuff.gui.goggles.diesel_engine.co2_full")
                            .withStyle(ChatFormatting.RED))
                    .forGoggles(tooltip);
        }
    }

    /**
     * Vom Mixin jeden Server-Tick aufgerufen. Eine laufende Engine erzeugt CO2 zwischen dem Leerlauf- und dem
     * Volllast-Wert, je nachdem wie stark das Stress-Netz ausgelastet ist ({@code load} = genutzte SU / verfuegbare SU).
     */
    public static void onEngineTick(BlockEntity engine, boolean running, float load, float throttle) {
        if (!running || !isEnabled()) {
            return;
        }
        double perTick = perTick(load, throttle);
        if (perTick <= 0) {
            return;
        }
        float produced = engine.getData(CO2_REMAINDER) + (float) perTick;
        int whole = (int) produced;
        engine.setData(CO2_REMAINDER, produced - whole);
        if (whole > 0) {
            int stored = engine.getData(STORED_CO2);
            engine.setData(STORED_CO2, Math.min(getCapacity(), stored + whole));
        }
        engine.setChanged();
    }

    /** CO2 aus einer einzelnen Engine abziehen. */
    private static int drainCo2(BlockEntity engine, int maxDrain, FluidAction action) {
        int stored = engine.getData(STORED_CO2);
        int amount = Math.min(stored, maxDrain);
        if (amount <= 0) {
            return 0;
        }
        if (action.execute()) {
            engine.setData(STORED_CO2, stored - amount);
            engine.setChanged();
        }
        return amount;
    }

    /**
     * Kombinierter Handler fuer den ganzen Engine-Verbund (siehe {@link EngineGroup}): Tank 0 ist der Treibstoff
     * (fuellen), Tank 1 das CO2 (abpumpen), Tank 2 die Luft (fuellen). Alles wird gleichmaessig auf die Engines
     * verteilt bzw. aus allen gesammelt. Ungezieltes Abpumpen liefert nur CO2, damit Pumpen keinen Treibstoff absaugen.
     */
    private static final class EngineHandler implements IFluidHandler {
        private final BlockEntity engine;
        private List<? extends BlockEntity> members = List.of();
        private long membersTick = Long.MIN_VALUE;

        private EngineHandler(BlockEntity engine) {
            this.engine = engine;
        }

        /** Verbund einmal pro Tick neu bestimmen; Rohre fragen oft mehrmals pro Tick. */
        private List<? extends BlockEntity> members() {
            Level level = engine.getLevel();
            if (level == null) {
                return List.of(engine);
            }
            long tick = level.getGameTime();
            if (tick != membersTick) {
                membersTick = tick;
                members = EngineGroup.collect(level, engine.getBlockPos());
                if (members.isEmpty()) {
                    members = List.of(engine);
                }
            }
            return members;
        }

        @Override
        public int getTanks() {
            return 3;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (tank == 0) {
                FluidStack result = FluidStack.EMPTY;
                for (BlockEntity member : members()) {
                    IFluidHandler fuel = CdgEngineAccess.fuelTank(member);
                    FluidStack stack = fuel == null ? FluidStack.EMPTY : fuel.getFluidInTank(0);
                    if (stack.isEmpty()) {
                        continue;
                    }
                    if (result.isEmpty()) {
                        result = stack.copy();
                    } else if (FluidStack.isSameFluidSameComponents(result, stack)) {
                        result.grow(stack.getAmount());
                    }
                }
                return result;
            }
            if (tank == 2) {
                if (!DieselEngineAir.isRequired()) {
                    return FluidStack.EMPTY;
                }
                int total = 0;
                for (BlockEntity member : members()) {
                    total += DieselEngineAir.getStored(member);
                }
                return total <= 0 ? FluidStack.EMPTY : new FluidStack(ModFluids.AIR.get(), total);
            }
            if (!isEnabled()) {
                return FluidStack.EMPTY;
            }
            int total = 0;
            for (BlockEntity member : members()) {
                total += member.getData(STORED_CO2);
            }
            return total <= 0 ? FluidStack.EMPTY : new FluidStack(ModFluids.CARBON_DIOXIDE.get(), total);
        }

        @Override
        public int getTankCapacity(int tank) {
            List<? extends BlockEntity> group = members();
            if (tank == 0) {
                int total = 0;
                for (BlockEntity member : group) {
                    IFluidHandler fuel = CdgEngineAccess.fuelTank(member);
                    total += fuel == null ? 0 : fuel.getTankCapacity(0);
                }
                return total;
            }
            int perEngine = tank == 2 ? DieselEngineAir.getCapacity() : FlareConfig.dieselCo2TankCapacityMb();
            return perEngine * group.size();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            if (tank == 2) {
                return DieselEngineAir.isRequired() && stack.is(ModFluids.AIR.get());
            }
            if (tank != 0) {
                return false;
            }
            IFluidHandler fuel = CdgEngineAccess.fuelTank(engine);
            return fuel != null && fuel.isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.is(ModFluids.CARBON_DIOXIDE.get())) {
                return 0;
            }
            if (resource.is(ModFluids.AIR.get())) {
                return EngineGroup.spread(members(), resource.getAmount(), action,
                        (member, amount, act) -> DieselEngineAir.fill(member, resource.copyWithAmount(amount), act));
            }
            return EngineGroup.spread(members(), resource.getAmount(), action, (member, amount, act) -> {
                IFluidHandler fuel = CdgEngineAccess.fuelTank(member);
                return fuel == null ? 0 : fuel.fill(resource.copyWithAmount(amount), act);
            });
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return FluidStack.EMPTY;
            }
            if (resource.is(ModFluids.CARBON_DIOXIDE.get())) {
                return drain(resource.getAmount(), action);
            }
            if (resource.is(ModFluids.AIR.get())) {
                return FluidStack.EMPTY;
            }
            int drained = EngineGroup.spread(members(), resource.getAmount(), action, (member, amount, act) -> {
                IFluidHandler fuel = CdgEngineAccess.fuelTank(member);
                return fuel == null ? 0 : fuel.drain(resource.copyWithAmount(amount), act).getAmount();
            });
            return drained <= 0 ? FluidStack.EMPTY : resource.copyWithAmount(drained);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (!isEnabled()) {
                return FluidStack.EMPTY;
            }
            int drained = EngineGroup.spread(members(), maxDrain, action, DieselEngineCarbonDioxide::drainCo2);
            return drained <= 0 ? FluidStack.EMPTY : new FluidStack(ModFluids.CARBON_DIOXIDE.get(), drained);
        }
    }
}
