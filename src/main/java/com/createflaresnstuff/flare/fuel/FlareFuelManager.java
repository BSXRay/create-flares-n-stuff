package com.createflaresnstuff.flare.fuel;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.config.FlareConfig;
import com.createflaresnstuff.network.SyncFlareFuelsPayload;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import com.simibubi.create.foundation.fluid.FluidHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Laedt die Flare-Treibstoffe aus data/<namespace>/flare_fuels und der Config-Fuel-Tabelle.
 * Portiert aus Create Propulsion: Simulated (GPL-3.0-or-later), ohne KubeJS-Anbindung.
 */
public class FlareFuelManager extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static final String DIRECTORY = "flare_fuels";

    private static Map<Fluid, FlareFuelProperties> fuelPropertiesMap = new HashMap<>();
    /** Brennraten aus der Config (Prozent / 100), live neu geladen wenn die Config sich aendert. */
    private static volatile Map<ResourceLocation, Float> configBurnRates = Map.of();

    public FlareFuelManager() {
        super(GSON, DIRECTORY);
    }

    public static Map<Fluid, FlareFuelProperties> getFuelPropertiesMap() {
        Map<Fluid, FlareFuelProperties> merged = new HashMap<>(fuelPropertiesMap);
        if (isLavaDisabled()) {
            merged.remove(Fluids.LAVA);
        }
        return merged;
    }

    /** Config neu einlesen (beim Laden/Aendern der Config-Datei und bei /reload). */
    public static void refreshConfigBurnRates() {
        configBurnRates = getConfiguredConsumptionOverrides();
    }

    private static boolean isLavaDisabled() {
        return ServerLifecycleHooks.getCurrentServer() != null && !FlareConfig.isLavaFuelEnabled();
    }

    private static Fluid toStill(@Nullable Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) {
            return Fluids.EMPTY;
        }
        try {
            return FluidHelper.convertToStill(fluid);
        } catch (NullPointerException ignored) {
            return Fluids.EMPTY;
        }
    }

    @Nullable
    public static FlareFuelProperties getProperties(Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) return null;
        fluid = toStill(fluid);
        if (fluid == Fluids.LAVA && isLavaDisabled()) {
            return null;
        }
        return fuelPropertiesMap.get(fluid);
    }

    /** Verbrauchsfaktor eines Treibstoffs: Config-Brennrate, sonst Wert aus dem Datapack, sonst 1. */
    public static float getBurnRate(Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) return 0.0f;
        fluid = toStill(fluid);
        Float configured = configBurnRates.get(BuiltInRegistries.FLUID.getKey(fluid));
        if (configured != null) return configured;
        FlareFuelProperties properties = fuelPropertiesMap.get(fluid);
        return properties == null ? 1.0f : properties.consumptionMultiplier();
    }

    @Override
    protected void apply(@Nonnull Map<ResourceLocation, JsonElement> pObject, @Nonnull ResourceManager resourceManager, @Nonnull ProfilerFiller profiler) {
        profiler.push(CreateFlaresNStuff.MODID + ":loading_flare_fuels");
        refreshConfigBurnRates();
        int[] stats = new int[3];
        fuelPropertiesMap = parseFuelProperties(pObject, stats);
        int addedByConfig = mergeConfigProperties(fuelPropertiesMap);
        LOGGER.info("[{}] Flare fuel reload complete: datapackParsed={}, skippedMissingMod={}, skippedMissingFluid={}, configAdded={}, total={}",
                CreateFlaresNStuff.MODID, stats[0], stats[1], stats[2], addedByConfig, fuelPropertiesMap.size());
        profiler.pop();
        // Clients bei /reload aktualisieren (beim Serverstart passiert das ueber das Datapack-Sync-Event).
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isRunning()) {
            PacketDistributor.sendToAllPlayers(SyncFlareFuelsPayload.create());
        }
    }

    public static void updateClient(Map<ResourceLocation, FlareFuelProperties> fuelMap) {
        Map<Fluid, FlareFuelProperties> newClientMap = new HashMap<>();
        fuelMap.forEach((rl, props) -> {
            Fluid fluid = BuiltInRegistries.FLUID.get(rl);
            if (fluid != null && fluid != Fluids.EMPTY) {
                newClientMap.put(fluid, props);
            }
        });
        fuelPropertiesMap = newClientMap;
    }

    private static Map<Fluid, FlareFuelProperties> parseFuelProperties(Map<ResourceLocation, JsonElement> pObject, int[] stats) {
        Map<Fluid, FlareFuelProperties> newMap = new HashMap<>();
        Map<ResourceLocation, Float> consumptionOverrides = getConfiguredConsumptionOverrides();
        for (Map.Entry<ResourceLocation, JsonElement> entry : pObject.entrySet()) {
            ResourceLocation file = entry.getKey();
            FlareFuelDefinition.CODEC.parse(JsonOps.INSTANCE, entry.getValue())
                    .resultOrPartial(error -> LOGGER.error("[{}] Failed to parse flare fuel definition from {}: {}", CreateFlaresNStuff.MODID, file, error))
                    .ifPresent(definition -> {
                        if (definition.requiredMod().isPresent() && !ModList.get().isLoaded(definition.requiredMod().get())) {
                            stats[1]++;
                            return;
                        }
                        Fluid fluid = definition.getFluid();
                        if (fluid == Fluids.EMPTY) {
                            stats[2]++;
                            return;
                        }
                        FlareFuelProperties properties = new FlareFuelProperties(
                                definition.consumptionMultiplier(),
                                definition.particle(),
                                definition.overrideTextures(),
                                definition.overrideColor().map(c -> c & 0xFFFFFF).orElse(null),
                                definition.useFluidColor());
                        ResourceLocation fluidId = BuiltInRegistries.FLUID.getKey(fluid);
                        if (consumptionOverrides.containsKey(fluidId)) {
                            properties = new FlareFuelProperties(
                                    consumptionOverrides.get(fluidId),
                                    properties.particleType(),
                                    properties.overrideTextures(),
                                    properties.overrideColor(),
                                    properties.useFluidColor());
                        }
                        newMap.put(fluid, properties);
                        stats[0]++;
                    });
        }
        return newMap;
    }

    /** "<fluid>=<burnRate>" -> Verbrauch (Prozent / 100). Bei mehreren Werten zaehlt der letzte. */
    private static Map<ResourceLocation, Float> getConfiguredConsumptionOverrides() {
        Map<ResourceLocation, Float> overrides = new HashMap<>();
        for (String rawEntry : FlareConfig.getFuelPropertiesOrDefault()) {
            if (rawEntry == null) continue;
            String entry = rawEntry.trim();
            int separator = entry.indexOf('=');
            if (separator <= 0 || separator == entry.length() - 1) continue;
            String[] values = entry.substring(separator + 1).trim().split(",");
            int column = values.length - 1;
            ResourceLocation rl = ResourceLocation.tryParse(entry.substring(0, separator).trim());
            if (rl == null) continue;
            try {
                float percent = Float.parseFloat(values[column].trim());
                if (percent >= 0.0f) {
                    overrides.put(rl, percent / 100.0f);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return overrides;
    }

    private static int mergeConfigProperties(Map<Fluid, FlareFuelProperties> map) {
        Map<ResourceLocation, Float> consumptionOverrides = getConfiguredConsumptionOverrides();
        int added = 0;
        for (Map.Entry<ResourceLocation, Float> entry : consumptionOverrides.entrySet()) {
            Fluid fluid = BuiltInRegistries.FLUID.get(entry.getKey());
            if (fluid == null || fluid == Fluids.EMPTY) {
                continue; // Mod mit diesem Treibstoff ist nicht installiert
            }
            FlareFuelProperties existing = map.get(fluid);
            if (existing == null) {
                map.put(fluid, new FlareFuelProperties(entry.getValue(), FlareParticleType.PLUME, List.of(), null, false));
                added++;
            } else if (Math.abs(existing.consumptionMultiplier() - entry.getValue()) > 1e-4) {
                map.put(fluid, new FlareFuelProperties(entry.getValue(),
                        existing.particleType(), existing.overrideTextures(), existing.overrideColor(), existing.useFluidColor()));
            }
        }
        return added;
    }
}
