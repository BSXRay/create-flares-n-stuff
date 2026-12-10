package com.createflaresnstuff.mixin;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lesezugriff auf die vom Netzwerk synchronisierte Last (SU) eines kinetischen Blocks. */
@Mixin(value = KineticBlockEntity.class, remap = false)
public interface KineticBlockEntityAccessor {
    @Accessor("stress")
    float cfns$getStress();

    @Accessor("capacity")
    float cfns$getCapacity();
}
