/*
 * Based on the Air Intake from Create: The Factory Must Grow.
 * Copyright (c) 2026 DrMangoTea. Code licensed under the MIT NON-AI License
 * (see LICENSES/MIT-NON-AI-TFMG.txt). Modified for Create Flares n Stuff.
 */

package com.createflaresnstuff.intake;

import static com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/** Zeichnet Gitter, grosse Gehaeuse (2x2/3x3), Wellenstumpf und das drehende Luefterrad. */
public class AirIntakeRenderer extends KineticBlockEntityRenderer<AirIntakeBlockEntity> {
    public static final PartialModel FRAME = partial("frame");
    public static final PartialModel FRAME_CLOSED = partial("frame_closed");
    public static final PartialModel MEDIUM = partial("block_medium");
    public static final PartialModel LARGE = partial("block_large");
    public static final PartialModel FAN_MEDIUM = partial("fan_medium");
    public static final PartialModel FAN_LARGE = partial("fan_large");

    private static PartialModel partial(String name) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath(CreateFlaresNStuff.MODID, "block/air_intake/" + name));
    }

    public AirIntakeRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    /** Laedt die Klasse frueh, damit die Teilmodelle vor dem Modell-Backen angemeldet sind. */
    public static void init() {
    }

    @Override
    protected void renderSafe(AirIntakeBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction direction = state.getValue(FACING);
        VertexConsumer vb = buffer.getBuffer(RenderType.cutoutMipped());

        // Gitter (offen) bzw. Deckel (ohne Wellenanschluss), minimal versetzt gegen Z-Fighting
        SuperByteBuffer frame = CachedBuffers.partialFacing(be.hasShaft ? FRAME : FRAME_CLOSED, state, direction)
                .light(light);
        float e = 0.001f;
        switch (direction) {
            case NORTH -> frame.translateZ(e);
            case SOUTH -> frame.translateZ(-e);
            case WEST -> frame.translateX(e);
            case EAST -> frame.translateX(-e);
            case UP -> frame.translateY(-e);
            case DOWN -> frame.translateY(e);
        }
        frame.renderInto(ms, vb);

        // Grosse Gehaeuse, vom Controller (Ecke) aus gezeichnet
        if (be.diameter == 2) {
            SuperByteBuffer chassis = CachedBuffers.partialFacing(MEDIUM, state, direction).light(light);
            if (direction == Direction.UP) {
                chassis.translateZ(1);
            }
            if (direction.getAxis().isVertical()) {
                chassis.translateX(1);
            }
            chassis.renderInto(ms, vb);
        }
        if (be.diameter == 3) {
            SuperByteBuffer chassis = CachedBuffers.partialFacing(LARGE, state, direction).light(light);
            if (direction.getAxis().isHorizontal()) {
                chassis.translateY(1);
                switch (direction) {
                    case NORTH -> chassis.translateX(1);
                    case SOUTH -> chassis.translateX(-1);
                    case EAST -> chassis.translateZ(1);
                    case WEST -> chassis.translateZ(-1);
                    default -> {
                    }
                }
            } else {
                chassis.translateZ(1).translateX(1);
            }
            chassis.renderInto(ms, vb);
        }

        int lightBehind = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(direction.getOpposite()));
        int lightInFront = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(direction));

        // Wellenstumpf hinten
        if (be.hasShaft) {
            SuperByteBuffer shaftHalf = CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state,
                    direction.getOpposite());
            standardKineticRotationTransform(shaftHalf, be, lightBehind).renderInto(ms, vb);
        }

        // Luefterrad: Teile eines grossen Einlasses zeichnen keins, der Controller zeichnet das grosse
        if (be.isUsedByController) {
            return;
        }
        PartialModel fanModel = switch (be.diameter) {
            case 2 -> FAN_MEDIUM;
            case 3 -> FAN_LARGE;
            default -> AllPartialModels.ENCASED_FAN_INNER;
        };
        SuperByteBuffer fan = CachedBuffers.partialFacing(fanModel, state, direction.getOpposite());

        if (direction.getAxis().isHorizontal()) {
            float x = 0;
            float z = 0;
            switch (direction) {
                case NORTH -> x = 1;
                case SOUTH -> x = -1;
                case WEST -> z = -1;
                case EAST -> z = 1;
                default -> {
                }
            }
            if (be.diameter == 3) {
                fan.translate(x, 1, z);
            } else if (be.diameter == 2) {
                fan.translate(x / 2, 0.5f, z / 2);
            }
        } else if (be.diameter == 2) {
            fan.translate(0.5f, 0, 0.5f);
        } else if (be.diameter == 3) {
            fan.translate(1, 0, 1);
        }

        float time = AnimationTickHolder.getRenderTime(be.getLevel());
        float speed = be.maxShaftSpeed * 2;
        if (speed > 0) {
            speed = Mth.clamp(speed, 80, 64 * 20);
        }
        float angle = (time * speed * 0.3f * Mth.DEG_TO_RAD) % Mth.TWO_PI;
        kineticRotationTransform(fan, be, direction.getAxis(), angle, lightInFront).renderInto(ms, vb);
    }
}
