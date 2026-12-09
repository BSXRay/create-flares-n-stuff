package com.createflaresnstuff.particle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Intersectiond;
import org.joml.Vector2d;
import org.joml.Vector3d;

/** Swept-Sphere-Kollision der Plume-Partikel mit Bloecken. Portiert aus Create Propulsion: Simulated (GPL-3.0-or-later), ohne Sable. */
public final class ParticleCollision {
    private ParticleCollision() {}

    public static Hit sweep(Level level, AABB bounds, Vec3 movement) {
        Vec3 center = bounds.getCenter();
        Vector3d start = new Vector3d(center.x, center.y, center.z);
        Vector3d delta = new Vector3d(movement.x, movement.y, movement.z);
        double radius = Math.max(bounds.getXsize(), Math.max(bounds.getYsize(), bounds.getZsize())) * 0.5d;
        AABB swept = bounds.expandTowards(movement);
        ParticleCollisionMath.Hit hit = scan(level, start, delta, radius, swept,
                level.getMinBuildHeight(), level.getMaxBuildHeight() - 1);
        return hit == null ? null : new Hit(hit.fraction(), movement.scale(hit.fraction()),
                new Vec3(hit.normal().x, hit.normal().y, hit.normal().z));
    }

    private static ParticleCollisionMath.Hit scan(Level level, Vector3d start, Vector3d movement,
                                                 double radius, AABB bounds, int minY, int maxY) {
        int y0 = Math.max(minY, (int) Math.floor(bounds.minY));
        int y1 = Math.min(maxY, (int) Math.floor(bounds.maxY));
        if (y0 > y1) return null;
        if (movement.lengthSquared() < 1.0e-20d) return null;
        Vector2d interval = new Vector2d();
        AABB rayBounds = bounds.inflate(radius);
        if (!Intersectiond.intersectRayAab(start.x, start.y, start.z, movement.x, movement.y, movement.z,
                rayBounds.minX, rayBounds.minY, rayBounds.minZ, rayBounds.maxX, rayBounds.maxY, rayBounds.maxZ, interval)) return null;
        Vector3d from = new Vector3d(start).fma(Math.max(0.0d, interval.x), movement);
        Vector3d to = new Vector3d(start).fma(Math.min(1.0d, interval.y), movement);
        ParticleCollisionMath.Hit[] best = {null};
        int padding = (int) Math.ceil(radius);
        BlockGetter.traverseBlocks(new Vec3(from.x, from.y, from.z), new Vec3(to.x, to.y, to.z), best, (result, center) -> {
            int x0 = Math.max((int) Math.floor(bounds.minX), center.getX() - padding);
            int x1 = Math.min((int) Math.floor(bounds.maxX), center.getX() + padding);
            int z0 = Math.max((int) Math.floor(bounds.minZ), center.getZ() - padding);
            int z1 = Math.min((int) Math.floor(bounds.maxZ), center.getZ() + padding);
            int lowY = Math.max(y0, center.getY() - padding);
            int highY = Math.min(y1, center.getY() + padding);
            if (x0 > x1 || lowY > highY || z0 > z1) return null;
            for (BlockPos pos : BlockPos.betweenClosed(x0, lowY, z0, x1, highY, z1)) {
                if (!level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()))) continue;
                var state = level.getBlockState(pos);
                if (state.isAir()) continue;
                for (AABB box : state.getCollisionShape(level, pos).toAabbs()) {
                    ParticleCollisionMath.Hit hit = ParticleCollisionMath.sweep(start, movement,
                            box.minX + pos.getX(), box.minY + pos.getY(), box.minZ + pos.getZ(),
                            box.maxX + pos.getX(), box.maxY + pos.getY(), box.maxZ + pos.getZ(), radius);
                    if (hit != null && (result[0] == null || hit.fraction() < result[0].fraction())) result[0] = hit;
                }
            }
            return null;
        }, result -> null);
        return best[0];
    }

    public record Hit(double fraction, Vec3 movement, Vec3 normal) {}
}
