package com.createflaresnstuff.mixin;

import com.createflaresnstuff.pump.IndustrialPumpBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Industriepumpe: auch an den Pumpenseiten rechnet Creates Pumpen-Logik mit der internen Drehzahl. */
@Mixin(targets = "com.simibubi.create.content.fluids.pump.PumpBlockEntity$PumpFluidTransferBehaviour", remap = false)
public abstract class PumpFluidTransferBehaviourMixin {
    @ModifyExpressionValue(method = "tick",
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/fluids/pump/PumpBlockEntity;getSpeed()F"))
    private float cfns$internalSpeed(float speed) {
        return ((BlockEntityBehaviour) (Object) this).blockEntity instanceof IndustrialPumpBlockEntity pump
                ? pump.getInternalSpeed() : speed;
    }
}
