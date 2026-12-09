package com.createflaresnstuff.flare.fuel;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Portiert aus Create Propulsion: Simulated (GPL-3.0-or-later). */
public record FlareFuelProperties(
        float consumptionMultiplier,
        FlareParticleType particleType,
        List<ResourceLocation> overrideTextures,
        Integer overrideColor,
        boolean useFluidColor
) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeFloat(consumptionMultiplier);
        buf.writeEnum(particleType);
        buf.writeCollection(overrideTextures, FriendlyByteBuf::writeResourceLocation);
        buf.writeBoolean(overrideColor != null);
        if (overrideColor != null) {
            buf.writeInt(overrideColor);
        }
        buf.writeBoolean(useFluidColor);
    }

    public static FlareFuelProperties decode(FriendlyByteBuf buf) {
        float consumption = buf.readFloat();
        FlareParticleType particle = buf.readEnum(FlareParticleType.class);
        List<ResourceLocation> textures = buf.readCollection(java.util.ArrayList::new, FriendlyByteBuf::readResourceLocation);
        Integer color = buf.readBoolean() ? buf.readInt() : null;
        boolean useFluidColor = buf.readBoolean();
        return new FlareFuelProperties(consumption, particle, textures, color, useFluidColor);
    }
}
