package com.createflaresnstuff.compat.cdg;

import java.util.List;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.config.FlareConfig;
import com.createflaresnstuff.registry.ModFluids;
import com.mojang.serialization.Codec;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Create Diesel Generators: Huge Diesel Engines brauchen Luft zum Laufen (abschaltbar in der Config).
 * Luft wird ueber dieselben Seiten wie der Treibstoff hineingepumpt; unter Last wird etwas mehr verbraucht.
 */
public final class DieselEngineAir {
    /** Eine ausgegangene Engine laeuft erst wieder an, wenn Luft fuer so viele Ticks da ist. */
    private static final int RESUME_TICKS = 20;

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, CreateFlaresNStuff.MODID);

    /** Gespeicherte Luft in mB pro Engine. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> STORED_AIR =
            ATTACHMENTS.register("diesel_engine_air", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());
    /** Bruchteile von mB, die schon verbraucht, aber noch nicht abgezogen wurden. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> AIR_REMAINDER =
            ATTACHMENTS.register("diesel_engine_air_remainder", () -> AttachmentType.builder(() -> 0.0f).serialize(Codec.FLOAT).build());

    /**
     * Luftreserve in Ticks: so lange laeuft die Engine ohne Luft weiter. -1 = voll (neue Engines).
     * Sie ist wieder voll, sobald der Lufttank weit genug gefuellt ist (Config).
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> AIR_RESERVE =
            ATTACHMENTS.register("diesel_engine_air_reserve", () -> AttachmentType.builder(() -> -1).serialize(Codec.INT).build());

    private DieselEngineAir() {
    }

    static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
    }

    public static boolean isRequired() {
        return FlareConfig.dieselEnginesRequireAir();
    }

    public static int getStored(BlockEntity engine) {
        return engine.getData(STORED_AIR);
    }

    public static int getCapacity() {
        return FlareConfig.dieselAirTankCapacityMb();
    }

    /** Verbrauch in mB/t: zwischen Leerlauf- und Volllastwert je nach Last, mal Drosselklappe. */
    public static double perTick(float load, float throttle) {
        double idle = FlareConfig.dieselAirIdleMbPerTick();
        double full = FlareConfig.dieselAirFullLoadMbPerTick();
        return (idle + (full - idle) * Math.clamp(load, 0.0f, 1.0f)) * Math.clamp(throttle, 0.0f, 1.0f);
    }

    /** Volle Reserve in Ticks (Config in Sekunden). */
    public static int getMaxReserve() {
        return FlareConfig.dieselAirReserveSeconds() * 20;
    }

    /** Verbleibende Reserve in Ticks. */
    public static int getReserve(BlockEntity engine) {
        int max = getMaxReserve();
        int reserve = engine.getData(AIR_RESERVE);
        return reserve < 0 ? max : Math.min(reserve, max);
    }

    /**
     * Ob die Engine mangels Luft steht. Sie geht erst aus, wenn keine Luft fuer den naechsten Tick da ist und
     * die Reserve leer ist, und laeuft erst wieder an, wenn Luft fuer {@link #RESUME_TICKS} Ticks da ist (sonst flackert sie).
     */
    public static boolean updateStarved(BlockEntity engine, boolean starved, float load, float throttle) {
        if (!isRequired()) {
            return false;
        }
        double need = perTick(load, throttle);
        if (need <= 0) {
            return false;
        }
        int stored = getStored(engine);
        if (starved) {
            return stored < Math.min(getCapacity(), Math.ceil(need * RESUME_TICKS));
        }
        return stored < Math.ceil(need) && getReserve(engine) <= 0;
    }

    /**
     * Vom Mixin jeden Server-Tick aufgerufen: eine laufende Engine verbraucht Luft, ohne Luft zehrt sie von der Reserve.
     * Die Reserve ist wieder voll, sobald der Lufttank (fast) voll ist (Prozent aus der Config).
     * Ein zu kleiner Lufteinlass fuellt den Tank nie und kann die Engine so nicht dauerhaft am Laufen halten.
     */
    public static void onEngineTick(BlockEntity engine, boolean running, float load, float throttle) {
        if (!isRequired()) {
            return;
        }
        int stored = getStored(engine);
        int max = getMaxReserve();
        int reserve = getReserve(engine);
        if (reserve < max && stored >= getCapacity() * FlareConfig.dieselAirReserveResetPercent() / 100.0) {
            engine.setData(AIR_RESERVE, max);
            engine.setChanged();
        }
        if (!running) {
            return;
        }
        double need = perTick(load, throttle);
        if (need <= 0) {
            return;
        }
        if (stored < Math.ceil(need)) {
            // Keine Luft: Reserve verbrauchen
            engine.setData(AIR_RESERVE, Math.max(0, getReserve(engine) - 1));
            engine.setChanged();
            return;
        }
        float used = engine.getData(AIR_REMAINDER) + (float) need;
        int whole = (int) used;
        engine.setData(AIR_REMAINDER, used - whole);
        if (whole > 0) {
            engine.setData(STORED_AIR, Math.max(0, stored - whole));
        }
        engine.setChanged();
    }

    static int fill(BlockEntity engine, FluidStack resource, IFluidHandler.FluidAction action) {
        if (!isRequired()) {
            return 0;
        }
        int stored = getStored(engine);
        int amount = Math.min(resource.getAmount(), getCapacity() - stored);
        if (amount <= 0) {
            return 0;
        }
        if (action.execute()) {
            engine.setData(STORED_AIR, stored + amount);
            engine.setChanged();
        }
        return amount;
    }

    static FluidStack tankContents(BlockEntity engine) {
        int stored = getStored(engine);
        return stored <= 0 || !isRequired() ? FluidStack.EMPTY : new FluidStack(ModFluids.AIR.get(), stored);
    }

    public static void addTooltip(List<Component> tooltip, int stored, int capacity, boolean starved, double rate,
            int reserve, int maxReserve) {
        CreateLang.builder().add(Component.translatable("fluid." + CreateFlaresNStuff.MODID + ".air"))
                .style(ChatFormatting.WHITE).forGoggles(tooltip);
        CreateLang.builder()
                .add(Component.literal("  "))
                .add(Component.literal(Integer.toString(stored)).withStyle(starved ? ChatFormatting.RED : ChatFormatting.AQUA))
                .add(Component.literal(" / ").withStyle(ChatFormatting.GRAY))
                .add(Component.literal(Integer.toString(capacity)).withStyle(ChatFormatting.AQUA))
                .add(Component.literal(" mB").withStyle(ChatFormatting.GRAY))
                .forGoggles(tooltip);
        DieselEngineCarbonDioxide.addRateLine(tooltip, CreateFlaresNStuff.MODID + ".gui.goggles.diesel_engine.air_usage", rate);
        if (maxReserve > 0) {
            ChatFormatting color = reserve >= maxReserve ? ChatFormatting.AQUA
                    : reserve > maxReserve / 3 ? ChatFormatting.GOLD : ChatFormatting.RED;
            CreateLang.builder()
                    .add(Component.literal("  "))
                    .add(Component.translatable(CreateFlaresNStuff.MODID + ".gui.goggles.diesel_engine.air_reserve")
                            .withStyle(ChatFormatting.GRAY))
                    .add(Component.literal(" " + (reserve + 19) / 20 + " / " + maxReserve / 20 + " s").withStyle(color))
                    .forGoggles(tooltip);
        }
        if (starved) {
            CreateLang.builder()
                    .add(Component.literal("  "))
                    .add(Component.translatable(CreateFlaresNStuff.MODID + ".gui.goggles.diesel_engine.air_missing")
                            .withStyle(ChatFormatting.RED))
                    .forGoggles(tooltip);
        }
    }
}
