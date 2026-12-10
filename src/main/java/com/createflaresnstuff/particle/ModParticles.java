package com.createflaresnstuff.particle;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.particle.exhaust.ExhaustSmokeParticleData;
import com.createflaresnstuff.particle.plume.PlumeParticleData;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModParticles {
    private static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, CreateFlaresNStuff.MODID);

    public static final DeferredHolder<ParticleType<?>, ParticleType<PlumeParticleData>> PLUME =
            PARTICLE_TYPES.register("plume", () -> new PlumeParticleData().createType());

    public static final DeferredHolder<ParticleType<?>, ParticleType<ExhaustSmokeParticleData>> EXHAUST_SMOKE =
            PARTICLE_TYPES.register("exhaust_smoke", () -> new ExhaustSmokeParticleData().createType());

    private ModParticles() {
    }

    public static void register(IEventBus modEventBus) {
        PARTICLE_TYPES.register(modEventBus);
    }

    /** Nur auf dem Client aufrufen. */
    public static void registerFactories(RegisterParticleProvidersEvent event) {
        new PlumeParticleData().register(PLUME.get(), event);
        new ExhaustSmokeParticleData().register(EXHAUST_SMOKE.get(), event);
    }
}
