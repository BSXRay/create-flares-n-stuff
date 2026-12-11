package com.createflaresnstuff.client;

import com.createflaresnstuff.intake.AirIntakeRenderer;
import com.createflaresnstuff.pump.IndustrialPumpRenderer;
import com.createflaresnstuff.particle.ModParticles;
import com.createflaresnstuff.registry.ModBlockEntities;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import com.createflaresnstuff.registry.ModFluids;
import net.neoforged.bus.api.IEventBus;

/** Nur clientseitige Registrierungen. */
public final class ClientSetup {
    private ClientSetup() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(ModParticles::registerFactories);
        modEventBus.addListener(ModFluids::registerClientExtensions);
        AirIntakeRenderer.init();
        IndustrialPumpRenderer.init();
        modEventBus.addListener(ClientSetup::registerRenderers);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.AIR_INTAKE.get(), AirIntakeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.INDUSTRIAL_PUMP.get(), IndustrialPumpRenderer::new);
    }
}
