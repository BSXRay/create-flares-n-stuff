package com.createflaresnstuff.mixin;

import java.util.List;

import com.createflaresnstuff.compat.cdg.DieselEngineCarbonDioxide;
import com.jesz.createdieselgenerators.content.diesel_engine.huge.HugeDieselEngineBlockEntity;
import com.jesz.createdieselgenerators.content.diesel_engine.huge.PoweredEngineShaftBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Huge Diesel Engine (Create Diesel Generators):
 * misst den verbrannten Treibstoff und rechnet daraus CO2, stoppt die Engine bei vollem CO2-Speicher
 * und zeigt den CO2-Speicher im Goggle-Tooltip.
 * Wird nur angewendet, wenn Create Diesel Generators installiert ist (siehe CompatMixinPlugin).
 */
@Mixin(value = HugeDieselEngineBlockEntity.class, remap = false)
public abstract class HugeDieselEngineMixin {
    @Unique
    private static final int CFNS_SYNC_INTERVAL = 10;

    @Unique
    private boolean cfns$blocked;
    @Unique
    private int cfns$syncTimer;
    @Unique
    private int cfns$lastSyncedCo2 = -1;

    // Vom Server synchronisiert (Client-Seite)
    @Unique
    private boolean cfns$clientEnabled;
    @Unique
    private int cfns$clientCo2;
    @Unique
    private int cfns$clientCapacity;

    @Unique
    private HugeDieselEngineBlockEntity cfns$self() {
        return (HugeDieselEngineBlockEntity) (Object) this;
    }

    // ------------------------------------------------------------ Tick

    @Inject(method = "tick", at = @At("HEAD"))
    private void cfns$beforeTick(CallbackInfo ci) {
        HugeDieselEngineBlockEntity self = cfns$self();
        if (self.getLevel() != null && !self.getLevel().isClientSide) {
            cfns$blocked = DieselEngineCarbonDioxide.updateBlocked(self, cfns$blocked);
        }
    }

    /** Bei vollem CO2-Speicher verhaelt sich die Engine wie ohne Treibstoff: kein Verbrennen, kein Antrieb, kein Sound. */
    @ModifyExpressionValue(method = {"tick", "tickClient"},
            at = @At(value = "INVOKE",
                    target = "Lcom/jesz/createdieselgenerators/content/diesel_engine/huge/HugeDieselEngineBlockEntity;enabled()Z"))
    private boolean cfns$disableWhenFull(boolean original) {
        return original && !cfns$blocked;
    }

    /** RETURN statt TAIL: tick() hat mehrere vorzeitige returns (z.B. ohne Welle oder ueberlastet). */
    @Inject(method = "tick", at = @At("RETURN"))
    private void cfns$afterTick(CallbackInfo ci) {
        HugeDieselEngineBlockEntity self = cfns$self();
        if (self.getLevel() == null || self.getLevel().isClientSide) {
            return;
        }
        PoweredEngineShaftBlockEntity engineShaft = self.getShaft();
        boolean running = engineShaft != null
                && !engineShaft.isOverStressed()
                && !cfns$blocked
                && self.enabled()
                && self.getThrottle() > 0;
        float load = 0;
        if (running) {
            KineticBlockEntityAccessor kinetic = (KineticBlockEntityAccessor) engineShaft;
            float capacity = kinetic.cfns$getCapacity();
            load = capacity > 0 ? kinetic.cfns$getStress() / capacity : 0;
        }
        DieselEngineCarbonDioxide.onEngineTick(self, running, load, self.getThrottle());

        boolean wasBlocked = cfns$blocked;
        cfns$blocked = DieselEngineCarbonDioxide.updateBlocked(self, cfns$blocked);
        if (cfns$blocked && !wasBlocked) {
            // Engine von der Welle abmelden, sonst liefert sie weiter Stress-Kapazitaet.
            PoweredEngineShaftBlockEntity shaft = self.getShaft();
            if (shaft != null) {
                shaft.removeGenerator(self.getBlockPos());
            }
        }

        int co2 = DieselEngineCarbonDioxide.getStored(self);
        boolean sync = cfns$blocked != wasBlocked;
        if (++cfns$syncTimer >= CFNS_SYNC_INTERVAL) {
            cfns$syncTimer = 0;
            sync |= co2 != cfns$lastSyncedCo2;
        }
        if (sync) {
            cfns$lastSyncedCo2 = co2;
            self.sendData();
        }
    }

    // ------------------------------------------------------------ Client-Sync

    @Inject(method = "write", at = @At("TAIL"))
    private void cfns$write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket) {
            HugeDieselEngineBlockEntity self = cfns$self();
            tag.putBoolean("CfnsCo2Enabled", DieselEngineCarbonDioxide.isEnabled());
            tag.putInt("CfnsCo2", DieselEngineCarbonDioxide.getStored(self));
            tag.putInt("CfnsCo2Capacity", DieselEngineCarbonDioxide.getCapacity());
            tag.putBoolean("CfnsCo2Blocked", cfns$blocked);
        }
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void cfns$read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket) {
            cfns$clientEnabled = tag.getBoolean("CfnsCo2Enabled");
            cfns$clientCo2 = tag.getInt("CfnsCo2");
            cfns$clientCapacity = tag.getInt("CfnsCo2Capacity");
            cfns$blocked = tag.getBoolean("CfnsCo2Blocked");
        }
    }

    // ------------------------------------------------------------ Goggles

    @Inject(method = "addToGoggleTooltip", at = @At("RETURN"), cancellable = true)
    private void cfns$addCo2Tooltip(List<Component> tooltip, boolean isPlayerSneaking, CallbackInfoReturnable<Boolean> cir) {
        if (!cfns$clientEnabled) {
            return;
        }
        DieselEngineCarbonDioxide.addTooltip(tooltip, cfns$clientCo2, cfns$clientCapacity, cfns$blocked);
        cir.setReturnValue(true);
    }
}
