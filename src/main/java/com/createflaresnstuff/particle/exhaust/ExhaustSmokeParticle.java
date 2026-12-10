package com.createflaresnstuff.particle.exhaust;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;

/**
 * Grau-schwarze Abgaswolke: schiesst aus dem Rohr, bremst ab, quillt auf, steigt langsam
 * und wird dabei heller und durchsichtiger.
 */
public class ExhaustSmokeParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float startSize;
    private final float startGray;
    private final float endGray;
    private final float rise;

    protected ExhaustSmokeParticle(ClientLevel level, double x, double y, double z,
                                   double vx, double vy, double vz, ExhaustSmokeParticleData data, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.hasPhysics = false;
        // Gleiche Luftreibung und gleicher Auftrieb wie der Vanilla-Rauch, damit beide gleich hoch steigen
        this.friction = 0.96f;
        this.gravity = 0.0f;

        float size = Math.max(0.05f, data.size());
        this.startSize = size * (0.85f + random.nextFloat() * 0.3f);
        this.quadSize = startSize * 0.5f;
        // Grosse Begrenzung, damit grosse Wolken am Bildrand nicht vorzeitig weggeschnitten werden
        setSize(startSize * 1.8f, startSize * 1.8f);
        this.lifetime = (int) ((45 + random.nextInt(45)) * Math.max(0.3f, data.lifeScale()));
        this.startGray = 0.05f + random.nextFloat() * 0.1f;
        this.endGray = 0.25f + random.nextFloat() * 0.12f;
        this.rise = 0.0035f + random.nextFloat() * 0.001f;
        this.roll = random.nextFloat() * Mth.TWO_PI;
        this.oRoll = roll;
        setColor(startGray, startGray, startGray);
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) {
            return;
        }
        float progress = (float) age / lifetime;

        // Aufquellen: am Anfang schnell, dann langsamer
        float grow = 1.0f + 0.8f * (1.0f - (1.0f - progress) * (1.0f - progress));
        quadSize = startSize * 0.5f * grow;

        // Auftrieb und leichtes Drehen
        yd += rise;
        oRoll = roll;
        roll += 0.01f * (1.0f - progress);

        // Von fast schwarz zu dunkelgrau; das Aufloesen am Ende uebernehmen die Textur-Frames
        float gray = Mth.lerp(progress, startGray, endGray);
        setColor(gray, gray, gray);

        setSpriteFromAge(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        // Deckend wie Vanilla-Rauch: halbtransparente Partikel werden je nach Blickwinkel falsch sortiert
        // und wirken dann von oben durchsichtig.
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    public static class Factory implements ParticleProvider<ExhaustSmokeParticleData> {
        private final SpriteSet sprites;

        public Factory(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(ExhaustSmokeParticleData data, ClientLevel level, double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new ExhaustSmokeParticle(level, x, y, z, vx, vy, vz, data, sprites);
        }
    }
}
