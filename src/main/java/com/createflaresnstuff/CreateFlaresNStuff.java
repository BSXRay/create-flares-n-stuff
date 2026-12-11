package com.createflaresnstuff;

import com.createflaresnstuff.client.ClientSetup;
import com.simibubi.create.api.stress.BlockStressValues;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import com.createflaresnstuff.compat.cdg.DieselEngineCarbonDioxide;
import com.createflaresnstuff.config.FlareConfig;
import com.createflaresnstuff.network.SyncFlareFuelsPayload;
import com.createflaresnstuff.particle.ModParticles;
import com.createflaresnstuff.registry.ModBlockEntities;
import com.createflaresnstuff.registry.ModBlocks;
import com.createflaresnstuff.registry.ModFluids;
import com.createflaresnstuff.registry.ModItems;
import com.createflaresnstuff.flare.fuel.FlareFuelManager;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(CreateFlaresNStuff.MODID)
public class CreateFlaresNStuff {
    public static final String MODID = "create_flares_n_stuff";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    /** Eigene Creative-Inventar-Seite fuer alles aus dieser Mod. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = CREATIVE_TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + MODID))
                    .icon(() -> ModItems.FLARE.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.FLARE.get());
                        output.accept(ModItems.EXHAUST.get());
                        output.accept(ModItems.AIR_INTAKE.get());
                        output.accept(ModItems.INDUSTRIAL_PUMP.get());
                        output.accept(ModFluids.CARBON_DIOXIDE_BUCKET.get());
                        output.accept(ModFluids.AIR_BUCKET.get());
                    })
                    .build());

    public CreateFlaresNStuff(IEventBus modEventBus, ModContainer modContainer) {
        ModFluids.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModParticles.register(modEventBus);
        DieselEngineCarbonDioxide.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.COMMON, FlareConfig.COMMON_SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, FlareConfig.CLIENT_SPEC);

        modEventBus.addListener(ModConfigEvent.Loading.class, event -> onConfigChanged(event.getConfig()));
        modEventBus.addListener(ModConfigEvent.Reloading.class, event -> onConfigChanged(event.getConfig()));
        modEventBus.addListener(this::registerPayloads);
        modEventBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(() ->
                BlockStressValues.IMPACTS.register(ModBlocks.INDUSTRIAL_PUMP.get(), FlareConfig::industrialPumpStressImpact)));

        NeoForge.EVENT_BUS.addListener(this::addReloadListeners);
        NeoForge.EVENT_BUS.addListener(this::onDatapackSync);

        if (FMLEnvironment.dist.isClient()) {
            ClientSetup.init(modEventBus);
        }
    }

    /** Brennraten aus der Config sofort uebernehmen, wenn die Config-Datei geaendert wird. */
    private static void onConfigChanged(ModConfig config) {
        if (config.getSpec() == FlareConfig.COMMON_SPEC) {
            FlareFuelManager.refreshConfigBurnRates();
        }
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(SyncFlareFuelsPayload.TYPE, SyncFlareFuelsPayload.STREAM_CODEC,
                SyncFlareFuelsPayload::handle);
    }

    private void addReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new FlareFuelManager());
    }

    /** Beim Einloggen und bei /reload die Treibstoff-Tabelle an die Clients schicken. */
    private void onDatapackSync(OnDatapackSyncEvent event) {
        SyncFlareFuelsPayload payload = SyncFlareFuelsPayload.create();
        if (event.getPlayer() != null) {
            PacketDistributor.sendToPlayer(event.getPlayer(), payload);
        } else {
            PacketDistributor.sendToAllPlayers(payload);
        }
    }
}
