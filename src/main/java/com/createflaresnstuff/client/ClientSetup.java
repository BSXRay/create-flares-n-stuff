package com.createflaresnstuff.client;

import com.createflaresnstuff.particle.ModParticles;
import net.neoforged.bus.api.IEventBus;

/** Nur clientseitige Registrierungen. */
public final class ClientSetup {
    private ClientSetup() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(ModParticles::registerFactories);
    }
}
