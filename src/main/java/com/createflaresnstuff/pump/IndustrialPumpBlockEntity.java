package com.createflaresnstuff.pump;

import java.util.List;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.config.FlareConfig;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Industriepumpe: wie Creates Mechanical Pump, aber fuer den Fluidtransport rechnet sie intern mit
 * Drehzahl x {@code rpmMultiplier}. Das kinetische Netz sieht weiter die echte Drehzahl.
 * Die Pumpen-Logik von Create liest die interne Drehzahl ueber PumpBlockEntityMixin / PumpFluidTransferBehaviourMixin.
 */
public class IndustrialPumpBlockEntity extends PumpBlockEntity {
    public IndustrialPumpBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static float rpmMultiplier() {
        return (float) FlareConfig.industrialPumpRpmMultiplier();
    }

    /** Drehzahl, mit der die Pumpe Fluide befoerdert. */
    public float getInternalSpeed() {
        return getSpeed() * rpmMultiplier();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        float internal = Math.abs(getInternalSpeed());
        // Create: Durchfluss pro Tick = Drehzahl / 2 (mindestens 1)
        int flow = internal <= 0 ? 0 : (int) Math.max(1, internal / 2f);
        CreateLang.builder()
                .add(Component.translatable(CreateFlaresNStuff.MODID + ".gui.goggles.industrial_pump.title"))
                .style(ChatFormatting.WHITE)
                .forGoggles(tooltip);
        CreateLang.builder()
                .add(Component.literal("  "))
                .add(Component.translatable(CreateFlaresNStuff.MODID + ".gui.goggles.industrial_pump.internal_speed")
                        .withStyle(ChatFormatting.GRAY))
                .add(Component.literal(" " + Math.round(internal) + " RPM").withStyle(ChatFormatting.AQUA))
                .forGoggles(tooltip);
        CreateLang.builder()
                .add(Component.literal("  "))
                .add(Component.translatable(CreateFlaresNStuff.MODID + ".gui.goggles.industrial_pump.flow")
                        .withStyle(ChatFormatting.GRAY))
                .add(Component.literal(" " + flow + " mB/t").withStyle(ChatFormatting.AQUA))
                .forGoggles(tooltip);
        return true;
    }
}
