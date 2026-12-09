package com.createflaresnstuff.flare.fuel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.List;
import java.util.Optional;

/** Format der Dateien (ein eventuelles "thrust_multiplier" aus dem Original wird ignoriert) in data/<namespace>/flare_fuels. Portiert aus Create Propulsion: Simulated (GPL-3.0-or-later). */
public record FlareFuelDefinition(
        ResourceLocation fluidId,
        float consumptionMultiplier,
        FlareParticleType particle,
        List<ResourceLocation> overrideTextures,
        Optional<Integer> overrideColor,
        boolean useFluidColor,
        Optional<String> requiredMod
) {
    public static final Codec<FlareFuelDefinition> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    ResourceLocation.CODEC.fieldOf("fluid").forGetter(FlareFuelDefinition::fluidId),
                    Codec.FLOAT.fieldOf("consumption_multiplier").forGetter(FlareFuelDefinition::consumptionMultiplier),
                    FlareParticleType.CODEC.optionalFieldOf("particle", FlareParticleType.PLUME).forGetter(FlareFuelDefinition::particle),
                    ResourceLocation.CODEC.listOf().optionalFieldOf("override_textures", List.of()).forGetter(FlareFuelDefinition::overrideTextures),
                    Codec.INT.optionalFieldOf("override_color").forGetter(FlareFuelDefinition::overrideColor),
                    Codec.BOOL.optionalFieldOf("use_fluid_color", false).forGetter(FlareFuelDefinition::useFluidColor),
                    Codec.STRING.optionalFieldOf("required_mod").forGetter(FlareFuelDefinition::requiredMod)
            ).apply(instance, FlareFuelDefinition::new));

    public Fluid getFluid() {
        Fluid fluid = BuiltInRegistries.FLUID.get(this.fluidId);
        return fluid == null ? Fluids.EMPTY : fluid;
    }
}
