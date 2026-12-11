package com.createflaresnstuff.config;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Flare-Einstellungen. Treibstofftabelle portiert aus PropulsionConfig von Create Propulsion: Simulated (GPL-3.0-or-later).
 * Die Standardliste behaelt das Original-Format "fluid=efficiency,burnRate"; verwendet wird nur burnRate.
 */
public final class FlareConfig {
    public static final ModConfigSpec COMMON_SPEC;
    public static final ModConfigSpec CLIENT_SPEC;

    public static final ModConfigSpec.IntValue FUEL_TANK_CAPACITY_MB;
    public static final ModConfigSpec.DoubleValue FUEL_MB_PER_TICK_AT_FULL_POWER;
    public static final ModConfigSpec.BooleanValue FLAME_DAMAGE_ENABLED;
    public static final ModConfigSpec.DoubleValue FLAME_DAMAGE;
    public static final ModConfigSpec.IntValue FLAME_FIRE_SECONDS;

    public static final ModConfigSpec.BooleanValue DIESEL_ENGINES_PRODUCE_CARBON_DIOXIDE;
    public static final ModConfigSpec.DoubleValue DIESEL_CO2_IDLE_MB_PER_TICK;
    public static final ModConfigSpec.DoubleValue DIESEL_CO2_FULL_LOAD_MB_PER_TICK;
    public static final ModConfigSpec.IntValue DIESEL_CO2_TANK_CAPACITY_MB;
    public static final ModConfigSpec.BooleanValue DIESEL_ENGINES_REQUIRE_AIR;
    public static final ModConfigSpec.DoubleValue DIESEL_AIR_IDLE_MB_PER_TICK;
    public static final ModConfigSpec.DoubleValue DIESEL_AIR_FULL_LOAD_MB_PER_TICK;
    public static final ModConfigSpec.IntValue DIESEL_AIR_TANK_CAPACITY_MB;
    public static final ModConfigSpec.IntValue DIESEL_AIR_RESERVE_SECONDS;
    public static final ModConfigSpec.IntValue DIESEL_AIR_RESERVE_RESET_PERCENT;

    public static final ModConfigSpec.DoubleValue AIR_INTAKE_SMALL_MB_PER_TICK;
    public static final ModConfigSpec.DoubleValue AIR_INTAKE_MEDIUM_MB_PER_TICK;
    public static final ModConfigSpec.DoubleValue AIR_INTAKE_LARGE_MB_PER_TICK;
    public static final ModConfigSpec.IntValue AIR_INTAKE_TANK_CAPACITY_MB;
    public static final ModConfigSpec.DoubleValue INDUSTRIAL_PUMP_RPM_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue INDUSTRIAL_PUMP_STRESS_IMPACT;

    private static final String LAVA_FUEL_ID = "minecraft:lava";
    public static final ModConfigSpec.BooleanValue LAVA_FUEL_ENABLED;
    public static final ModConfigSpec.IntValue LAVA_FUEL_BURN_RATE;
    private static final Map<String, ModConfigSpec.IntValue> FUEL_BURN_RATE_ENTRIES = new LinkedHashMap<>();
    public static final ModConfigSpec.ConfigValue<String> ADDITIONAL_FLARE_FUEL_PROPERTY_LINES;

    public static final ModConfigSpec.BooleanValue DISABLE_PARTICLE_PHYSICS;
    public static final ModConfigSpec.IntValue CLIENT_PARTICLES_PER_TICK;

    static {
        ModConfigSpec.Builder common = new ModConfigSpec.Builder();
        common.comment("Flare: burns excess liquid fuel. Power is set by the redstone signal (0-15).").push("flare");
        FUEL_TANK_CAPACITY_MB = common.comment("Internal fuel tank capacity in millibuckets. Applies to newly loaded flares.")
                .defineInRange("fuelTankCapacityMb", 1000, 250, 10000000);
        FUEL_MB_PER_TICK_AT_FULL_POWER = common.comment(
                        "Fuel burned in millibuckets per tick at redstone 15 (multiplied by the fuel's burnRate / 100).",
                        "Example: 10 = half a bucket per second. Changes apply live.")
                .defineInRange("fuelMbPerTickAtFullPower", 10.0d, 0.0001d, 10000.0d);
        FLAME_DAMAGE_ENABLED = common.comment("If true, mobs and players inside the flame get hurt and set on fire.")
                .define("flameDamageEnabled", true);
        FLAME_DAMAGE = common.comment("Damage (half hearts) dealt every 10 ticks at redstone 15. Scales with the flare's power.")
                .defineInRange("flameDamage", 4.0d, 0.0d, 1000.0d);
        FLAME_FIRE_SECONDS = common.comment("How many seconds entities keep burning after touching the flame. 0 = no fire.")
                .defineInRange("flameFireSeconds", 4, 0, 600);
        common.pop();

        common.comment("Air Intake: produces air while turned by a shaft. Output scales linearly with RPM.")
                .push("airIntake");
        AIR_INTAKE_SMALL_MB_PER_TICK = common.comment("Air (mB per tick) of a single 1x1 Air Intake at 256 RPM.")
                .defineInRange("smallMbPerTickAt256Rpm", 40.0d, 0.0d, 100000.0d);
        AIR_INTAKE_MEDIUM_MB_PER_TICK = common.comment("Air (mB per tick) of a 2x2 Air Intake at 256 RPM.")
                .defineInRange("mediumMbPerTickAt256Rpm", 200.0d, 0.0d, 100000.0d);
        AIR_INTAKE_LARGE_MB_PER_TICK = common.comment("Air (mB per tick) of a 3x3 Air Intake at 256 RPM.")
                .defineInRange("largeMbPerTickAt256Rpm", 540.0d, 0.0d, 100000.0d);
        AIR_INTAKE_TANK_CAPACITY_MB = common.comment(
                        "Air a 1x1 Air Intake can hold before it stops filling. 2x2 holds 4x, 3x3 holds 9x as much.")
                .defineInRange("tankCapacityMb", 1000, 1, 10000000);
        common.pop();

        common.comment("Industrial Pump: a Mechanical Pump that internally runs at a multiple of its input RPM.")
                .push("industrialPump");
        INDUSTRIAL_PUMP_RPM_MULTIPLIER = common.comment(
                        "The pump moves fluid as if it turned at RPM x this value (the kinetic network still sees the real RPM).",
                        "10 means one Industrial Pump moves as much fluid as 10 Mechanical Pumps (flow per tick = RPM / 2).")
                .defineInRange("rpmMultiplier", 10.0d, 1.0d, 1000.0d);
        INDUSTRIAL_PUMP_STRESS_IMPACT = common.comment(
                        "Stress impact in SU per RPM (Mechanical Pump: 4).")
                .defineInRange("stressImpact", 40.0d, 0.0d, 100000.0d);
        common.pop();

        common.comment("Create Diesel Generators integration (only active if that mod is installed).")
                .push("createDieselGenerators");
        DIESEL_ENGINES_PRODUCE_CARBON_DIOXIDE = common.comment(
                        "If true, Huge Diesel Engines produce carbon dioxide while burning fuel.",
                        "While on, every side except the shaft side accepts Create pipes: fuel goes in, carbon dioxide can be pumped out.",
                        "If false, the engine behaves like normal Create Diesel Generators again.")
                .define("dieselEnginesProduceCarbonDioxide", true);
        DIESEL_CO2_IDLE_MB_PER_TICK = common.comment(
                        "Carbon dioxide (mB per tick) a running Huge Diesel Engine produces with no stress load (0% SU used).")
                .defineInRange("carbonDioxideIdleMbPerTick", 2.0d, 0.0d, 100000.0d);
        DIESEL_CO2_FULL_LOAD_MB_PER_TICK = common.comment(
                        "Carbon dioxide (mB per tick) at full stress load (100% of the network's SU used).",
                        "Between idle and full load the amount scales linearly with the load. Changes apply live.")
                .defineInRange("carbonDioxideFullLoadMbPerTick", 20.0d, 0.0d, 100000.0d);
        DIESEL_CO2_TANK_CAPACITY_MB = common.comment(
                        "Carbon dioxide each Huge Diesel Engine can hold before the excess is lost.")
                .defineInRange("carbonDioxideTankCapacityMb", 1000, 1, 10000000);
        DIESEL_ENGINES_REQUIRE_AIR = common.comment(
                        "If true, Huge Diesel Engines need air (e.g. from an Air Intake) piped in to run.",
                        "Without enough air they stop like without fuel. If false, they run without air.")
                .define("dieselEnginesRequireAir", true);
        DIESEL_AIR_IDLE_MB_PER_TICK = common.comment(
                        "Air (mB per tick) a running Huge Diesel Engine consumes with no stress load (0% SU used).")
                .defineInRange("airIdleMbPerTick", 20.0d, 0.0d, 100000.0d);
        DIESEL_AIR_FULL_LOAD_MB_PER_TICK = common.comment(
                        "Air (mB per tick) at full stress load (100% of the network's SU used).",
                        "Between idle and full load the amount scales linearly with the load. Changes apply live.")
                .defineInRange("airFullLoadMbPerTick", 25.0d, 0.0d, 100000.0d);
        DIESEL_AIR_TANK_CAPACITY_MB = common.comment("Air each Huge Diesel Engine can hold.")
                .defineInRange("airTankCapacityMb", 1000, 1, 10000000);
        DIESEL_AIR_RESERVE_SECONDS = common.comment(
                        "How many seconds a Huge Diesel Engine keeps running without air before it stops.",
                        "The reserve is full again once the air tank is filled to airReserveResetPercent.")
                .defineInRange("airReserveSeconds", 30, 0, 3600);
        DIESEL_AIR_RESERVE_RESET_PERCENT = common.comment(
                        "How full (in percent) an engine's air tank must be to refill the air reserve.")
                .defineInRange("airReserveResetPercent", 45, 0, 100);
        common.pop();

        common.comment("Fuel tables.").push("fuels");
        common.comment("Lava as a flare fuel.").push("lava");
        LAVA_FUEL_ENABLED = common.comment(
                        "If false, lava cannot be used as fuel, even if a datapack or additionalFlareFuelLines defines it.")
                .define("enabled", true);
        LAVA_FUEL_BURN_RATE = common.comment("Burn rate percentage for lava (100 = normal, 200 = burns twice as much).")
                .defineInRange("burnRate", 100, 0, 10000);
        common.pop();
        common.comment("Flare fuels by fluid id. burnRate is a percentage of fuelMbPerTickAtFullPower. Changes apply live.");
        common.push("fuelProperties");
        for (String entry : defaultFuelProperties()) {
            String[] split = entry.split("=", 2);
            if (split.length != 2) continue;
            String fluidId = split[0];
            String[] values = split[1].split(",", 2);
            if (values.length != 2) continue;
            int burnRate;
            try {
                burnRate = Integer.parseInt(values[1].trim());
            } catch (NumberFormatException ignored) {
                continue;
            }
            common.push(configKeyForFluidId(fluidId));
            FUEL_BURN_RATE_ENTRIES.put(fluidId,
                    common.comment("Burn rate percentage for " + fluidId + ".")
                            .defineInRange("burnRate", burnRate, 0, 10000));
            common.pop();
        }
        common.pop();
        ADDITIONAL_FLARE_FUEL_PROPERTY_LINES = common.comment(
                        "Additional flare fuels separated by ';' (fluid_id=burnRatePercent), for example: mod:fuel=100;mod:other=150.",
                        "Use for fluids that do not have a fuelProperties subsection. Entries here override matching fluids from the table above.")
                .define("additionalFlareFuelLines", "");
        common.pop();
        COMMON_SPEC = common.build();

        ModConfigSpec.Builder client = new ModConfigSpec.Builder();
        client.comment("Flare flame rendering.").push("flareFlames");
        DISABLE_PARTICLE_PHYSICS = client.comment("Disable flame particle collisions.")
                .define("disableParticlePhysics", false);
        CLIENT_PARTICLES_PER_TICK = client.comment("Maximum flame particles per tick per burning flare.")
                .defineInRange("particlesPerTick", 4, 0, 64);
        client.pop();
        CLIENT_SPEC = client.build();
    }

    private FlareConfig() {
    }

    private static List<String> defaultFuelProperties() {
        return new ArrayList<>(List.of(
                "createpropulsion:turpentine=100,150",

                "ad_astra:cryo_fuel=230,60",
                "ad_astra:fuel=115,100",
                "ad_astra:hydrogen=230,90",

                "createaddition:bioethanol=75,135",
                "createaddition:seed_oil=55,170",

                "createdieselgenerators:biodiesel=90,110",
                "createdieselgenerators:diesel=100,100",
                "createdieselgenerators:ethanol=70,140",
                "createdieselgenerators:gasoline=125,80",
                "createdieselgenerators:plant_oil=55,170",

                "gtceu:benzene=110,100",
                "gtceu:bio_diesel=90,110",
                "gtceu:butadiene=110,100",
                "gtceu:butane=125,80",
                "gtceu:butene=115,90",
                "gtceu:cetane_boosted_diesel=150,75",
                "gtceu:coal_gas=70,145",
                "gtceu:diesel=100,100",
                "gtceu:ethane=110,95",
                "gtceu:ethanol=70,140",
                "gtceu:ethylene=105,100",
                "gtceu:gasoline=125,80",
                "gtceu:high_octane_gasoline=175,60",
                "gtceu:light_fuel=100,105",
                "gtceu:lpg=120,85",
                "gtceu:methane=105,95",
                "gtceu:methanol=60,155",
                "gtceu:naphtha=95,105",
                "gtceu:natural_gas=100,105",
                "gtceu:nitrobenzene=150,80",
                "gtceu:octane=125,85",
                "gtceu:phenol=85,125",
                "gtceu:propane=115,90",
                "gtceu:propene=110,95",
                "gtceu:refinery_gas=105,100",
                "gtceu:rocket_fuel=230,85",
                "gtceu:sulfuric_gas=80,135",
                "gtceu:sulfuric_light_fuel=80,135",
                "gtceu:sulfuric_naphtha=75,140",
                "gtceu:toluene=105,105",
                "gtceu:uu_matter=1000,25",
                "gtceu:wood_gas=60,160",

                "hbm:balefire=750,5",
                "hbm:biofuel=90,110",
                "hbm:biogas=65,165",
                "hbm:coalgas=110,100",
                "hbm:coalgas_leaded=125,85",
                "hbm:deuterium=230,90",
                "hbm:diesel=100,100",
                "hbm:diesel_crack=95,110",
                "hbm:diesel_crack_reform=140,80",
                "hbm:diesel_reform=150,75",
                "hbm:ethanol=70,140",
                "hbm:gas=80,125",
                "hbm:gas_coker=85,115",
                "hbm:gasoline=125,80",
                "hbm:gasoline_leaded=150,65",
                "hbm:heatingoil=75,145",
                "hbm:heatingoil_vacuum=90,120",
                "hbm:heavyoil=60,170",
                "hbm:heavyoil_vacuum=75,140",
                "hbm:hydrogen=230,90",
                "hbm:kerosene=230,90",
                "hbm:kerosene_reform=280,60",
                "hbm:lightoil=100,105",
                "hbm:lightoil_crack=95,115",
                "hbm:lightoil_ds=115,90",
                "hbm:lightoil_vacuum=110,95",
                "hbm:lpg=120,85",
                "hbm:naphtha=95,105",
                "hbm:naphtha_coker=100,100",
                "hbm:naphtha_crack=90,115",
                "hbm:naphtha_ds=110,90",
                "hbm:nitan=500,15",
                "hbm:oxyhydrogen=180,110",
                "hbm:petroil=80,135",
                "hbm:petroil_leaded=95,110",
                "hbm:petroleum=110,95",
                "hbm:reclaimed=70,155",
                "hbm:reformate=150,70",
                "hbm:reformgas=150,65",
                "hbm:smear=60,175",
                "hbm:syngas=100,110",
                "hbm:tritium=230,90",
                "hbm:xylene=140,75",

                "immersiveengineering:biodiesel=90,110",
                "immersiveengineering:creosote=50,180",
                "immersiveengineering:ethanol=70,140",
                "immersiveengineering:high_power_biodiesel=105,95",
                "immersiveengineering:plantoil=55,170",

                "immersivepetroleum:diesel_sulfur=100,100",

                "mekanism:hydrogen=230,90",

                "mekanismdieselgenerators:biodiesel=90,110",
                "mekanismdieselgenerators:diesel=100,100",
                "mekanismdieselgenerators:gasoline=125,80",
                "mekanismdieselgenerators:heavy_fuel=85,125",
                "mekanismdieselgenerators:hydrogen=230,90",
                "mekanismdieselgenerators:kerosene=230,90",
                "mekanismdieselgenerators:methane=105,95",
                "mekanismdieselgenerators:naphtha=95,105",

                "mekanismgenerators:bioethanol=75,135",

                "modern_industrialization:biodiesel=90,110",
                "modern_industrialization:boosted_diesel=150,75",
                "modern_industrialization:creosote=50,180",
                "modern_industrialization:diesel=100,100",
                "modern_industrialization:heavy_fuel=85,125",
                "modern_industrialization:hydrogen=230,90",
                "modern_industrialization:light_fuel=100,105",
                "modern_industrialization:naphtha=95,105",
                "modern_industrialization:raw_biodiesel=70,145",
                "modern_industrialization:synthetic_oil=75,140",
                "modern_industrialization:uu_matter=1000,25",

                "northstar:biofuel=80,125",
                "northstar:hydrocarbon=130,75",
                "northstar:hydrogen=230,90",
                "northstar:liquid_hydrogen=230,90",
                "northstar:methane=105,95",

                "petrochem:diesel=100,100",
                "petrochem:fuel_oil=85,125",
                "petrochem:gasoline=125,80",
                "petrochem:hydrogen=230,90",
                "petrochem:kerosene=230,90",
                "petrochem:lpg=120,85",

                "stellaris:diesel=100,100",
                "stellaris:fuel=115,100",
                "stellaris:hydrogen=230,90",

                "tfmg:butane=125,80",
                "tfmg:creosote=50,180",
                "tfmg:diesel=100,100",
                "tfmg:furnace_gas=45,190",
                "tfmg:gasoline=125,80",
                "tfmg:hydrogen=230,90",
                "tfmg:kerosene=230,90",
                "tfmg:lpg=120,85",
                "tfmg:naphtha=95,105",
                "tfmg:propane=115,90"
        ));
    }

    private static String configKeyForFluidId(String fluidId) {
        return fluidId
                .replace(':', '_')
                .replace('/', '_')
                .replace('.', '_')
                .replace('-', '_');
    }

    public static List<? extends String> getFuelPropertiesOrDefault() {
        LinkedHashMap<String, String> merged = new LinkedHashMap<>();
        for (Map.Entry<String, ModConfigSpec.IntValue> e : FUEL_BURN_RATE_ENTRIES.entrySet()) {
            try {
                merged.put(e.getKey(), String.valueOf(e.getValue().get()));
            } catch (IllegalStateException ignored) {
                // Config not ready - skip entry
            }
        }
        if (merged.isEmpty()) {
            for (String entry : defaultFuelProperties()) {
                String[] split = entry.split("=", 2);
                String[] values = split[1].split(",");
                merged.put(split[0], values[values.length - 1].trim());
            }
        }
        if (isLavaFuelEnabled()) {
            merged.put(LAVA_FUEL_ID, String.valueOf(orDefault(LAVA_FUEL_BURN_RATE)));
        }
        try {
            for (String raw : ADDITIONAL_FLARE_FUEL_PROPERTY_LINES.get().split(";")) {
                String line = raw.trim();
                int sep = line.indexOf('=');
                if (sep <= 0 || sep >= line.length() - 1) continue;
                String fluidId = line.substring(0, sep).trim();
                String rhs = line.substring(sep + 1).trim();
                if (ResourceLocation.tryParse(fluidId) == null || rhs.isEmpty()) continue;
                merged.put(fluidId, rhs);
            }
        } catch (IllegalStateException ignored) {
            // ignore until config load completes
        }
        List<String> out = new ArrayList<>(merged.size());
        for (Map.Entry<String, String> e : merged.entrySet()) {
            out.add(e.getKey() + "=" + e.getValue());
        }
        return out;
    }

    public static boolean isLavaFuelEnabled() {
        return orDefault(LAVA_FUEL_ENABLED);
    }

    public static int fuelTankCapacityMb() {
        return orDefault(FUEL_TANK_CAPACITY_MB);
    }

    public static double fuelMbPerTickAtFullPower() {
        return orDefault(FUEL_MB_PER_TICK_AT_FULL_POWER);
    }

    public static boolean dieselEnginesProduceCarbonDioxide() {
        return orDefault(DIESEL_ENGINES_PRODUCE_CARBON_DIOXIDE);
    }

    public static double dieselCo2IdleMbPerTick() {
        return orDefault(DIESEL_CO2_IDLE_MB_PER_TICK);
    }

    public static double dieselCo2FullLoadMbPerTick() {
        return orDefault(DIESEL_CO2_FULL_LOAD_MB_PER_TICK);
    }

    public static int dieselCo2TankCapacityMb() {
        return orDefault(DIESEL_CO2_TANK_CAPACITY_MB);
    }

    public static boolean dieselEnginesRequireAir() {
        return orDefault(DIESEL_ENGINES_REQUIRE_AIR);
    }

    public static double dieselAirIdleMbPerTick() {
        return orDefault(DIESEL_AIR_IDLE_MB_PER_TICK);
    }

    public static double dieselAirFullLoadMbPerTick() {
        return orDefault(DIESEL_AIR_FULL_LOAD_MB_PER_TICK);
    }

    public static int dieselAirTankCapacityMb() {
        return orDefault(DIESEL_AIR_TANK_CAPACITY_MB);
    }

    public static int dieselAirReserveSeconds() {
        return orDefault(DIESEL_AIR_RESERVE_SECONDS);
    }

    public static int dieselAirReserveResetPercent() {
        return orDefault(DIESEL_AIR_RESERVE_RESET_PERCENT);
    }

    /** Luft in mB/t bei 256 RPM fuer Durchmesser 1, 2 oder 3. */
    public static double airIntakeMbPerTickAt256Rpm(int diameter) {
        return switch (diameter) {
            case 2 -> orDefault(AIR_INTAKE_MEDIUM_MB_PER_TICK);
            case 3 -> orDefault(AIR_INTAKE_LARGE_MB_PER_TICK);
            default -> orDefault(AIR_INTAKE_SMALL_MB_PER_TICK);
        };
    }

    public static double industrialPumpRpmMultiplier() {
        return orDefault(INDUSTRIAL_PUMP_RPM_MULTIPLIER);
    }

    public static double industrialPumpStressImpact() {
        return orDefault(INDUSTRIAL_PUMP_STRESS_IMPACT);
    }

    public static int airIntakeTankCapacityMb() {
        return orDefault(AIR_INTAKE_TANK_CAPACITY_MB);
    }

    public static boolean flameDamageEnabled() {
        return orDefault(FLAME_DAMAGE_ENABLED);
    }

    public static double flameDamage() {
        return orDefault(FLAME_DAMAGE);
    }

    public static int flameFireSeconds() {
        return orDefault(FLAME_FIRE_SECONDS);
    }

    public static int clientParticlesPerTick() {
        return clientOrDefault(CLIENT_PARTICLES_PER_TICK);
    }

    public static boolean disableParticlePhysics() {
        return clientOrDefault(DISABLE_PARTICLE_PHYSICS);
    }

    private static <T> T orDefault(ModConfigSpec.ConfigValue<T> value) {
        try {
            return value.get();
        } catch (IllegalStateException ignored) {
            return value.getDefault();
        }
    }

    private static <T> T clientOrDefault(ModConfigSpec.ConfigValue<T> value) {
        if (!CLIENT_SPEC.isLoaded()) {
            return value.getDefault();
        }
        return orDefault(value);
    }
}
