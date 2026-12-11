package com.createflaresnstuff.intake;

import java.util.List;

import net.minecraft.world.level.block.entity.BlockEntity;

/** Etwas, das Luft verbraucht (z.B. eine Huge Diesel Engine). Wird von Mixins implementiert. */
public interface AirConsumer {
    /** Luft in mB/t, die dieser Verbraucher gerade braucht (auch wenn er mangels Luft steht). */
    float cfns$airDemand();

    /** Alle Verbraucher, die ueber diesen mitversorgt werden (Engine-Verbund), inklusive diesem. */
    List<? extends BlockEntity> cfns$airGroup();
}
