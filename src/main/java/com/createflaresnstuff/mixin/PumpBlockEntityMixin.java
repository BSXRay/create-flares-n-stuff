package com.createflaresnstuff.mixin;

import com.createflaresnstuff.pump.IndustrialPumpBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Industriepumpe: Creates Pumpen-Logik rechnet beim Verteilen ins Rohrnetz mit der internen Drehzahl (RPM x Faktor). */
@Mixin(value = PumpBlockEntity.class, remap = false)
public abstract class PumpBlockEntityMixin {
    @ModifyExpressionValue(method = "distributePressureTo",
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/fluids/pump/PumpBlockEntity;getSpeed()F"))
    private float cfns$internalSpeed(float speed) {
        return (Object) this instanceof IndustrialPumpBlockEntity pump ? pump.getInternalSpeed() : speed;
    }
}
