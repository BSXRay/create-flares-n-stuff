package com.createflaresnstuff.pump;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/** Dreht das Pumpenrad. Zeichnet immer selbst (es gibt kein Flywheel-Visual fuer diesen Block). */
public class IndustrialPumpRenderer extends KineticBlockEntityRenderer<PumpBlockEntity> {
    public static final PartialModel COG = PartialModel.of(
            ResourceLocation.fromNamespaceAndPath(CreateFlaresNStuff.MODID, "block/industrial_pump/cog"));

    public IndustrialPumpRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    /** Frueh aufrufen, damit das Partial-Model vor dem Laden der Modelle bekannt ist. */
    public static void init() {
    }

    @Override
    protected void renderSafe(PumpBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
            int light, int overlay) {
        BlockState state = getRenderedBlockState(be);
        renderRotatingBuffer(be, getRotatedModel(be, state), ms, buffer.getBuffer(getRenderType(be, state)), light);
    }

    @Override
    protected SuperByteBuffer getRotatedModel(PumpBlockEntity be, BlockState state) {
        return CachedBuffers.partialFacing(COG, state);
    }
}
