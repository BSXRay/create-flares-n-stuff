package com.createflaresnstuff.mixin;

import com.createflaresnstuff.compat.cdg.EngineGroup;
import com.jesz.createdieselgenerators.content.diesel_engine.huge.HugeDieselEngineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Huge Diesel Engine (Create Diesel Generators): Redstone gilt fuer den ganzen Verbund aneinanderliegender Engines.
 * Ein Hebel an irgendeiner Engine schaltet alle ab, ein analoges Signal steuert alle gleich.
 */
@Mixin(value = HugeDieselEngineBlock.class, remap = false)
public abstract class HugeDieselEngineBlockMixin {
    @Inject(method = "neighborChanged", at = @At("HEAD"), cancellable = true)
    private void cfns$sharedRedstone(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
            boolean isMoving, CallbackInfo ci) {
        if (level.isClientSide) {
            return;
        }
        EngineGroup.updateRedstone(level, pos);
        ci.cancel();
    }
}
