package com.createflaresnstuff.particle.plume;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.particle.FlareParticle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nonnull;
import java.util.List;

/** Feuer-Plume, die nach ~20 Ticks in Rauch uebergeht. Portiert aus Create Propulsion: Simulated (GPL-3.0-or-later). */
public class PlumeParticle extends FlareParticle {
    //Plume
    protected float getPlumeSpread() { return 0.12f; }
    protected float getPlumeBaseQuadSize() { return 1.0f; }
    protected float getPlumeFriction() { return 0.99f; }
    protected float getPlumeSpeedMultiplier() { return 0.144f; }
    protected int getPlumeBaseLifetime() { return 40; }
    //Smoke
    protected float getSmokeSpreadMagnitude() { return 0.03f; }
    protected float getSmokeFriction() { return 0.96f; }
    protected float getSmokeBaseLift() { return 0.02f; }

    private enum ParticleState {
        PLUME, SMOKE
    }

    private final SpriteSet spriteSet;
    /** Reihenfolge wie in particles/plume.json: plume5, plume6, dann 7 Rauch-Frames. */
    private static final int PLUME_SPRITE_COUNT = 2;
    private static final int SMOKE_SPRITE_COUNT = 7;
    private static final int TOTAL_SPRITE_COUNT = PLUME_SPRITE_COUNT + SMOKE_SPRITE_COUNT;
    /** Nummern der Graustufen-Plume-Texturen (plumeN_grayscale) fuer eingefaerbte Treibstoffe. */
    private static final int[] GRAYSCALE_PLUME_NUMBERS = {5, 6};
    private static final int BASE_SMOKE_TRANSITION_AGE = 20;

    private ParticleState currentState;
    private final float currentSpeedMultiplier;
    private final float currentFriction;

    private final int smokeTransitionAge;
    private final float smokeLift;
    private final double smokeRiseSpeed;
    private final Vec3 spreadDirection;
    private final float spreadMagnitude;
    private final List<ResourceLocation> overrideTextures;
    private TextureAtlasSprite[] cachedOverrideSprites;
    private TextureAtlasSprite[] grayscaleSprites;
    private final float startupProgress;
    private final float trailCoverage;

    float baseSize;
    /** Normales Feuer (keine Fluid-Farbe/Override-Textur): dann gibt es Flare-Faerbung und dunklen Rauch. */
    private final boolean flareColoring;
    private final float buoyancyFactor;

    protected PlumeParticle(ClientLevel level, double x, double y, double z,
                            double dxSource, double dySource, double dzSource,
                            SpriteSet spriteSet, PlumeParticleData data) {
        super(level, x, y, z, spriteSet);
        this.spriteSet = spriteSet;
        this.overrideTextures = data.overrideTextures();
        this.startupProgress = data.startupProgress() == null ? 1.0f : Mth.clamp(data.startupProgress(), 0.0f, 1.0f);
        this.inheritedVelocity = data.inheritedVelocity();
        this.trailCoverage = data.trailCoverage();
        // Unten ca. einen halben Block breit, wird nach oben hin kleiner (siehe tick)
        this.quadSize = 0.36f * (0.7f + this.random.nextFloat() * 0.45f)
                * (data.overrideSize() == null ? 1.0f : data.overrideSize())
                * Mth.lerp(this.startupProgress, 1.2f, 1.0f);
        // Ab und zu ein dicker Flammenstoss
        if (this.random.nextFloat() < 0.12f) this.quadSize *= 1.3f;
        this.baseSize = this.quadSize;
        this.flareColoring = data.overrideColor() == null && data.overrideTextures().isEmpty();
        this.lifetime = Math.round(Mth.lerp(this.startupProgress, 28.0f, getPlumeBaseLifetime())) + random.nextInt(5);
        this.friction = getPlumeFriction();
        float ignitionSpread = Mth.lerp(this.startupProgress, 4.0f, 1.0f);
        this.xd = dxSource + getRandomSpread() * ignitionSpread;
        this.yd = dySource + getRandomSpread() * ignitionSpread;
        this.zd = dzSource + getRandomSpread() * ignitionSpread;
        this.hasPhysics = true;
        this.currentSpeedMultiplier = getPlumeSpeedMultiplier() * Mth.lerp(this.startupProgress, 1.45f, 1.0f);
        this.currentFriction = getPlumeFriction();
        this.currentState = ParticleState.PLUME;
        //Calculate spread direction
        Vec3 initialVel = new Vec3(this.xd, this.yd, this.zd).normalize();
        // 0 = Flamme zeigt nach oben, 1 = liegt seitlich oder zeigt nach unten
        this.buoyancyFactor = Mth.clamp(1.0f - (float) initialVel.y, 0.0f, 1.0f);
        Vec3 nonParallel = new Vec3(1, 0, 0);
        if (Math.abs(initialVel.dot(nonParallel)) > 0.99) {
            nonParallel = new Vec3(0, 1, 0);
        }
        Vec3 u = initialVel.cross(nonParallel).normalize();
        Vec3 v = initialVel.cross(u).normalize();
        double randomAngle = this.random.nextDouble() * 2.0 * Math.PI;
        this.spreadDirection = u.scale(Math.cos(randomAngle)).add(v.scale(Math.sin(randomAngle)));
        this.spreadMagnitude = (0.1f + this.random.nextFloat() * (0.8f - 0.1f))
                * Mth.lerp(this.startupProgress, 2.0f, 1.0f);
        this.smokeTransitionAge = BASE_SMOKE_TRANSITION_AGE + this.random.nextIntBetweenInclusive(-6, 3);
        this.smokeRiseSpeed = 0.3d + this.random.nextDouble() * 0.2d;
        this.smokeLift = getSmokeBaseLift() + -0.01f + this.random.nextFloat() * (0.03f - -0.01f);

        if (!this.overrideTextures.isEmpty()) {
            try {
                var atlas = Minecraft.getInstance().getTextureAtlas(PARTICLES_ATLAS);
                this.cachedOverrideSprites = new TextureAtlasSprite[this.overrideTextures.size()];
                for (int i = 0; i < this.overrideTextures.size(); i++) {
                    this.cachedOverrideSprites[i] = atlas.apply(this.overrideTextures.get(i));
                }
            } catch (Exception ignored) {
                this.cachedOverrideSprites = null;
            }
        }

        if (data.overrideColor() != null && this.overrideTextures.isEmpty()) {
            var atlas = (TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(PARTICLES_ATLAS);
            this.grayscaleSprites = new TextureAtlasSprite[PLUME_SPRITE_COUNT];
            for (int i = 0; i < PLUME_SPRITE_COUNT; i++) {
                this.grayscaleSprites[i] = atlas.getSprite(ResourceLocation.fromNamespaceAndPath(
                        CreateFlaresNStuff.MODID, "plume/plume" + GRAYSCALE_PLUME_NUMBERS[i] + "_grayscale"));
            }
        }

        this.pickSprite();
        if (data.overrideColor() == null) {
            setColor(0xFFFFFF);
        } else {
            int rgb = data.overrideColor() & 0xFFFFFF;
            this.setColor(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f);
        }
        setAlpha(1.0f - this.trailCoverage);
    }

    @Override
    public void tick() {
        updateScale();
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }

        this.move(this.xd * this.currentSpeedMultiplier, this.yd * this.currentSpeedMultiplier,
                this.zd * this.currentSpeedMultiplier);
        //Smoke update
        if (currentState == ParticleState.PLUME && this.age >= this.smokeTransitionAge) {
            currentState = ParticleState.SMOKE;
            if (this.flareColoring) {
                setColor(0.2f, 0.19f, 0.18f); // russiger Oelrauch
            } else {
                setColor(0xFFFFFF);
            }
            this.friction = getSmokeFriction();
        }
        if (currentState == ParticleState.SMOKE) {
            // Rauch bremst seitlich ab, steigt ruhig nach oben und treibt mit dem Wind
            Vec3 wind = wind(this.level);
            this.xd = Mth.lerp(0.2d, this.xd, wind.x * 0.6d);
            this.zd = Mth.lerp(0.2d, this.zd, wind.z * 0.6d);
            this.yd = Mth.lerp(0.15d, this.yd, this.smokeRiseSpeed);
        } else {
            // Flamme biegt sich mit dem Wind und schwankt hin und her, oben staerker als unten
            Vec3 wind = wind(this.level);
            float plumeAge = Mth.clamp((float) this.age / (float) this.smokeTransitionAge, 0.2f, 1.0f);
            float bend = 0.012f * plumeAge;
            Vec3 sway = sway(this.level, wind);
            this.xd += wind.x * bend + sway.x * 0.03f * plumeAge;
            this.zd += wind.z * bend + sway.z * 0.03f * plumeAge;
            // Heisse Gase steigen: liegt die Flare seitlich, biegt sich die Flamme Richtung Himmel
            this.yd += 0.07f * plumeAge * this.buoyancyFactor;
            // Vereinzelt Funken, die aus der Flamme aufsteigen
            if (this.flareColoring && this.random.nextFloat() < 0.012f) {
                this.level.addParticle(ParticleTypes.SMALL_FLAME, this.x, this.y, this.z,
                        wind.x * 0.02d + (this.random.nextDouble() - 0.5d) * 0.02d,
                        0.04d + this.random.nextDouble() * 0.04d,
                        wind.z * 0.02d + (this.random.nextDouble() - 0.5d) * 0.02d);
            }
        }
        //Visual update
        float percent = (float) this.age / (float) this.lifetime;
        if (currentState == ParticleState.PLUME) {
            // quadSize ist die halbe Kantenlaenge
            float plumeProgress = Mth.clamp((float) this.age / (float) this.smokeTransitionAge, 0.0f, 1.0f);
            float flicker = 0.85f + this.random.nextFloat() * 0.3f;
            this.quadSize = this.baseSize * (1.0f - 0.7f * plumeProgress) * flicker * particleSize();
            if (this.flareColoring) {
                // Unten hell und heiss, zur Spitze hin tiefer orange-rot
                this.setColor(1.0f, Mth.lerp(plumeProgress, 1.0f, 0.72f), Mth.lerp(plumeProgress, 1.0f, 0.55f));
            }
        } else {
            this.quadSize = (0.3f + percent * 0.15f) * particleSize();
            if (this.flareColoring) {
                // Rauch wird beim Aufsteigen heller und verduennt sich
                float smokeProgress = Mth.clamp((float) (this.age - this.smokeTransitionAge)
                        / (float) Math.max(1, this.lifetime - this.smokeTransitionAge), 0.0f, 1.0f);
                float gray = Mth.lerp(smokeProgress, 0.2f, 0.45f);
                this.setColor(gray, gray * 0.97f, gray * 0.95f);
            }
        }
        //Additional smoke spread (that starts a bit before particle becomes smoke)
        int presmokeAge = this.smokeTransitionAge - 5;
        if (this.age >= presmokeAge && !this.hasCollided) {
            float smokePercent = (this.age - presmokeAge) / (this.lifetime - presmokeAge);
            float agedSpreadMagnitude = (0.8f - smokePercent) * this.spreadMagnitude;
            this.xd += spreadDirection.x * getSmokeSpreadMagnitude() * agedSpreadMagnitude;
            this.yd += spreadDirection.y * getSmokeSpreadMagnitude() * agedSpreadMagnitude;
            this.zd += spreadDirection.z * getSmokeSpreadMagnitude() * agedSpreadMagnitude;
        }

        //Friction
        this.xd *= this.currentFriction;
        this.yd *= this.currentFriction;
        this.zd *= this.currentFriction;

        this.pickSprite();
        float reveal = Mth.clamp(this.age / 2.0f, 0.0f, 1.0f);
        this.setAlpha(Mth.lerp(reveal, 1.0f - this.trailCoverage, 1.0f));
    }

    /** Gemeinsamer, langsam drehender Wind, damit alle Flares gleich wehen. */
    private static Vec3 wind(ClientLevel level) {
        double t = level.getGameTime();
        double angle = t * 0.0015d + Math.sin(t * 0.01d) * 0.6d;
        double strength = 0.5d + Math.sin(t * 0.023d) * 0.35d + Math.sin(t * 0.091d) * 0.15d;
        return new Vec3(Math.cos(angle) * strength, 0.0d, Math.sin(angle) * strength);
    }

    /** Schnelles Hin- und Herschwanken quer zum Wind, mit unregelmaessigen Boeen. */
    private static Vec3 sway(ClientLevel level, Vec3 wind) {
        double t = level.getGameTime();
        double amount = Math.sin(t * 0.13d) * 0.6d + Math.sin(t * 0.31d + 1.7d) * 0.3d + Math.sin(t * 0.07d + 0.4d) * 0.4d;
        double gust = Math.sin(t * 0.21d + 2.3d) * 0.35d;
        double length = Math.max(1.0e-3d, Math.sqrt(wind.x * wind.x + wind.z * wind.z));
        double px = -wind.z / length;
        double pz = wind.x / length;
        return new Vec3(px * amount + wind.x / length * gust, 0.0d, pz * amount + wind.z / length * gust);
    }

    @Override
    public int getLightColor(float partialTick) {
        // Die Flamme selbst leuchtet immer voll, der Rauch wird normal beleuchtet
        return currentState == ParticleState.PLUME ? LightTexture.FULL_BRIGHT : super.getLightColor(partialTick);
    }

    private void pickSprite() {
        int frameIndex;
        if (currentState == ParticleState.PLUME) {
            float plumeProgress = (float) this.age / (float) this.smokeTransitionAge;
            int plumeFrame = (int) (plumeProgress * PLUME_SPRITE_COUNT);
            frameIndex = Mth.clamp(plumeFrame, 0, PLUME_SPRITE_COUNT - 1);
        } else {
            int ageInSmokePhase = this.age - this.smokeTransitionAge;
            int smokePhaseDuration = this.lifetime - this.smokeTransitionAge;
            int smokeFrame = smokePhaseDuration <= 0 ? 0 : (ageInSmokePhase * SMOKE_SPRITE_COUNT) / smokePhaseDuration;
            smokeFrame = Mth.clamp(smokeFrame, 0, SMOKE_SPRITE_COUNT - 1);
            frameIndex = PLUME_SPRITE_COUNT + smokeFrame;
        }

        if (currentState == ParticleState.PLUME && this.grayscaleSprites != null) {
            this.setSprite(this.grayscaleSprites[frameIndex]);
            return;
        }
        if (this.cachedOverrideSprites != null) {
            this.setSprite(this.cachedOverrideSprites[frameIndex % this.cachedOverrideSprites.length]);
            return;
        }
        // get(i, n - 1) liefert bei n Sprites genau den i-ten Sprite
        this.setSprite(this.spriteSet.get(frameIndex, TOTAL_SPRITE_COUNT - 1));
    }

    float getRandomSpread() {
        return (random.nextFloat() * 2.0f - 1.0f) * getPlumeSpread();
    }

    @Nonnull
    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_LIT;
    }

    public static class Factory implements ParticleProvider<PlumeParticleData> {
        private final SpriteSet spriteSet;

        public Factory(SpriteSet plumeSpriteSet) {
            this.spriteSet = plumeSpriteSet;
        }

        @Override
        public Particle createParticle(@Nonnull PlumeParticleData data, @Nonnull ClientLevel level,
                                       double x, double y, double z, double dx, double dy, double dz) {
            return new PlumeParticle(level, x, y, z, dx, dy, dz, this.spriteSet, data);
        }
    }
}
