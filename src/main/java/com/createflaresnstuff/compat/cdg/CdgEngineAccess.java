package com.createflaresnstuff.compat.cdg;

import com.jesz.createdieselgenerators.content.diesel_engine.huge.HugeDieselEngineBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/** Direkter Zugriff auf Create-Diesel-Generators-Klassen; wird nur geladen, wenn die Mod installiert ist. */
final class CdgEngineAccess {
    private CdgEngineAccess() {
    }

    @Nullable
    static IFluidHandler fuelTank(BlockEntity engine) {
        return engine instanceof HugeDieselEngineBlockEntity huge ? huge.getTank() : null;
    }
}
