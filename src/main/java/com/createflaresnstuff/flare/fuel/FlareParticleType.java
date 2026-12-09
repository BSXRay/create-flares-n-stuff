package com.createflaresnstuff.flare.fuel;

import com.createflaresnstuff.particle.plume.PlumeParticleData;
import com.mojang.serialization.Codec;
import net.minecraft.core.particles.ParticleOptions;

import java.util.Locale;

/**
 * Portiert aus Create Propulsion: Simulated (GPL-3.0-or-later).
 * PLASMA wird von den mitgelieferten Fuels nicht genutzt und faellt hier auf die Plume-Partikel zurueck.
 */
public enum FlareParticleType {
    NONE,
    PLUME,
    PLASMA;

    public static final Codec<FlareParticleType> CODEC = Codec.STRING.xmap(
            FlareParticleType::fromString,
            FlareParticleType::serializedName
    );

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static FlareParticleType fromString(String value) {
        if (value == null) {
            return PLUME;
        }
        try {
            return FlareParticleType.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return PLUME;
        }
    }

    public ParticleOptions createParticleOptions(FlareFuelProperties properties) {
        return new PlumeParticleData(properties.overrideTextures(), properties.overrideColor());
    }
}
