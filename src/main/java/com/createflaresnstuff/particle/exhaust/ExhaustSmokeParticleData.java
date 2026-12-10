package com.createflaresnstuff.particle.exhaust;

import com.createflaresnstuff.particle.ModParticles;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.foundation.particle.ICustomParticleDataWithSprite;
import net.minecraft.client.particle.ParticleEngine.SpriteParticleRegistration;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Dunkler Abgasrauch. {@code size} ist die Breite in Bloecken beim Austritt,
 * {@code lifeScale} verlaengert die Lebensdauer (groessere Wolken bleiben laenger).
 */
public record ExhaustSmokeParticleData(float size, float lifeScale)
        implements ParticleOptions, ICustomParticleDataWithSprite<ExhaustSmokeParticleData> {

    public ExhaustSmokeParticleData() {
        this(1.0f, 1.0f);
    }

    @Override
    public ParticleType<?> getType() {
        return ModParticles.EXHAUST_SMOKE.get();
    }

    @Override
    public MapCodec<ExhaustSmokeParticleData> getCodec(ParticleType<ExhaustSmokeParticleData> type) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.FLOAT.optionalFieldOf("size", 1.0f).forGetter(ExhaustSmokeParticleData::size),
                Codec.FLOAT.optionalFieldOf("life_scale", 1.0f).forGetter(ExhaustSmokeParticleData::lifeScale)
        ).apply(instance, ExhaustSmokeParticleData::new));
    }

    @Override
    public StreamCodec<? super RegistryFriendlyByteBuf, ExhaustSmokeParticleData> getStreamCodec() {
        return StreamCodec.composite(
                ByteBufCodecs.FLOAT, ExhaustSmokeParticleData::size,
                ByteBufCodecs.FLOAT, ExhaustSmokeParticleData::lifeScale,
                ExhaustSmokeParticleData::new);
    }

    @Override
    public SpriteParticleRegistration<ExhaustSmokeParticleData> getMetaFactory() {
        return ExhaustSmokeParticle.Factory::new;
    }
}
