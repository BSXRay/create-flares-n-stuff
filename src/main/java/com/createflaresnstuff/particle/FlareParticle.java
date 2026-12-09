package com.createflaresnstuff.particle;

import com.createflaresnstuff.config.FlareConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Basis fuer Flare-Partikel. Portiert aus Create Propulsion: Simulated (GPL-3.0-or-later), ohne Sable-Sublevels. */
public abstract class FlareParticle extends SimpleAnimatedParticle {
    protected static final ResourceLocation PARTICLES_ATLAS = ResourceLocation.withDefaultNamespace("textures/atlas/particles.png");
    private float particleScale = 1.0f;
    protected Vec3 inheritedVelocity = Vec3.ZERO;
    protected boolean hasCollided;

    protected FlareParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z, sprites, 0.0f);
    }

    @Override
    public Particle scale(float factor) {
        super.scale(factor);
        particleScale *= factor;
        setSize(0.2f * particleScale, 0.2f * particleScale);
        return this;
    }

    protected float particleSize() {
        return particleScale;
    }

    protected void updateScale() {
        setSize(0.2f * particleScale, 0.2f * particleScale);
    }

    @Override
    public void move(double dx, double dy, double dz) {
        Vec3 movement = new Vec3(dx, dy, dz).add(inheritedVelocity);
        ParticleCollision.Hit hit = FlareConfig.disableParticlePhysics()
                ? null : ParticleCollision.sweep(level, getBoundingBox(), movement);
        onGround = false;
        if (hit != null) {
            double epsilon = 1.0e-5d;
            Vec3 normal = hit.normal();
            movement = hit.movement().add(normal.scale(epsilon));
            onGround = normal.y > 0.6d;
            hasCollided = true;
            collide(normal);
            double inheritedNormal = inheritedVelocity.dot(normal);
            if (inheritedNormal < 0.0d) inheritedVelocity = inheritedVelocity.subtract(normal.scale(inheritedNormal));
        }
        setBoundingBox(getBoundingBox().move(movement));
        setLocationFromBoundingbox();
    }

    protected void collide(Vec3 normal) {
        Vec3 velocity = new Vec3(xd, yd, zd);
        double dot = velocity.dot(normal);
        if (dot >= 0.0d) return;
        Vec3 tangent = velocity.subtract(normal.scale(dot));
        Vec3 axis = Math.abs(normal.y) > 0.9d ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 side = normal.cross(axis).normalize();
        axis = side.cross(normal).normalize();
        double angle = random.nextDouble() * Math.PI * 2.0d;
        Vec3 spread = axis.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
        double incidence = -dot / velocity.length();
        Vec3 result = normal.scale(-dot * 0.1d)
                .add(tangent.scale(Math.sqrt(Math.max(0.0d, 1.0d - incidence * incidence))))
                .add(spread.scale(velocity.length() * incidence)).normalize().scale(velocity.length() * 0.9d);
        xd = result.x;
        yd = result.y;
        zd = result.z;
    }
}
