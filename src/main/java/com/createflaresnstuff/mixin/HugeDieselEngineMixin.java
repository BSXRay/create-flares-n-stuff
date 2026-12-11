package com.createflaresnstuff.mixin;

import java.util.List;

import com.createflaresnstuff.compat.cdg.DieselEngineAir;
import com.createflaresnstuff.compat.cdg.DieselEngineCarbonDioxide;
import com.createflaresnstuff.compat.cdg.EngineGroup;
import com.createflaresnstuff.intake.AirConsumer;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.jesz.createdieselgenerators.content.diesel_engine.huge.HugeDieselEngineBlockEntity;
import com.jesz.createdieselgenerators.content.diesel_engine.huge.PoweredEngineShaftBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.HolderLookup;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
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
 * und zeigt den CO2-Speicher im Goggle-Tooltip. Verbraucht ausserdem Luft und stoppt ohne Luft.
 * Wird nur angewendet, wenn Create Diesel Generators installiert ist (siehe CompatMixinPlugin).
 */
@Mixin(value = HugeDieselEngineBlockEntity.class, remap = false)
public abstract class HugeDieselEngineMixin implements AirConsumer {
    @Unique
    private static final int CFNS_SYNC_INTERVAL = 10;

    /** Engine steht: CO2 voll oder Luft fehlt. */
    @Unique
    private boolean cfns$blocked;
    @Unique
    private boolean cfns$co2Full;
    @Unique
    private boolean cfns$airStarved;
    @Unique
    private float cfns$lastLoad;
    @Unique
    private int cfns$lastSyncedAir = -1;
    /** Aktuelle Raten in mB/t (Server berechnet, Client zeigt an). */
    @Unique
    private float cfns$airRate;
    @Unique
    private float cfns$co2Rate;
    @Unique
    private float cfns$lastSyncedAirRate = -1;
    @Unique
    private float cfns$lastSyncedCo2Rate = -1;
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
    private boolean cfns$clientAirRequired;
    @Unique
    private int cfns$clientAir;
    @Unique
    private int cfns$clientAirCapacity;
    @Unique
    private int cfns$clientAirReserve;
    @Unique
    private int cfns$clientAirMaxReserve;
    @Unique
    private int cfns$lastSyncedReserve = -1;

    @Unique
    private HugeDieselEngineBlockEntity cfns$self() {
        return (HugeDieselEngineBlockEntity) (Object) this;
    }

    // ------------------------------------------------------------ Luftbedarf fuers Rohrnetz (Air Intake Tooltip)

    @Override
    public float cfns$airDemand() {
        HugeDieselEngineBlockEntity self = cfns$self();
        if (!DieselEngineAir.isRequired() || !self.enabled() || self.getThrottle() <= 0) {
            return 0;
        }
        return (float) DieselEngineAir.perTick(cfns$lastLoad, self.getThrottle());
    }

    @Override
    public List<? extends BlockEntity> cfns$airGroup() {
        HugeDieselEngineBlockEntity self = cfns$self();
        return self.getLevel() == null ? List.of(self) : EngineGroup.collect(self.getLevel(), self.getBlockPos());
    }

    // ------------------------------------------------------------ Tick

    @Inject(method = "tick", at = @At("HEAD"))
    private void cfns$beforeTick(CallbackInfo ci) {
        HugeDieselEngineBlockEntity self = cfns$self();
        if (self.getLevel() != null && !self.getLevel().isClientSide) {
            cfns$updateFlags(self);
        }
    }

    @Unique
    private void cfns$updateFlags(HugeDieselEngineBlockEntity self) {
        cfns$co2Full = DieselEngineCarbonDioxide.updateBlocked(self, cfns$co2Full);
        cfns$airStarved = DieselEngineAir.updateStarved(self, cfns$airStarved, cfns$lastLoad, self.getThrottle());
        cfns$blocked = cfns$co2Full || cfns$airStarved;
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
        if (running) {
            cfns$lastLoad = load;
        }
        DieselEngineCarbonDioxide.onEngineTick(self, running, load, self.getThrottle());
        DieselEngineAir.onEngineTick(self, running, load, self.getThrottle());
        cfns$airRate = running && DieselEngineAir.isRequired()
                ? (float) DieselEngineAir.perTick(load, self.getThrottle()) : 0;
        cfns$co2Rate = running && DieselEngineCarbonDioxide.isEnabled()
                ? (float) DieselEngineCarbonDioxide.perTick(load, self.getThrottle()) : 0;

        boolean wasBlocked = cfns$blocked;
        boolean wasStarved = cfns$airStarved;
        cfns$updateFlags(self);
        if (cfns$blocked && !wasBlocked) {
            // Engine von der Welle abmelden, sonst liefert sie weiter Stress-Kapazitaet.
            PoweredEngineShaftBlockEntity shaft = self.getShaft();
            if (shaft != null) {
                shaft.removeGenerator(self.getBlockPos());
            }
        }

        int co2 = DieselEngineCarbonDioxide.getStored(self);
        int air = DieselEngineAir.getStored(self);
        int reserve = DieselEngineAir.getReserve(self);
        boolean sync = cfns$blocked != wasBlocked || cfns$airStarved != wasStarved;
        if (++cfns$syncTimer >= CFNS_SYNC_INTERVAL) {
            cfns$syncTimer = 0;
            sync |= co2 != cfns$lastSyncedCo2 || air != cfns$lastSyncedAir || reserve != cfns$lastSyncedReserve
                    || Math.abs(cfns$airRate - cfns$lastSyncedAirRate) > 0.05f
                    || Math.abs(cfns$co2Rate - cfns$lastSyncedCo2Rate) > 0.05f;
        }
        if (sync) {
            cfns$lastSyncedCo2 = co2;
            cfns$lastSyncedAir = air;
            cfns$lastSyncedReserve = reserve;
            cfns$lastSyncedAirRate = cfns$airRate;
            cfns$lastSyncedCo2Rate = cfns$co2Rate;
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
            tag.putBoolean("CfnsCo2Blocked", cfns$co2Full);
            tag.putBoolean("CfnsAirRequired", DieselEngineAir.isRequired());
            tag.putInt("CfnsAir", DieselEngineAir.getStored(self));
            tag.putInt("CfnsAirCapacity", DieselEngineAir.getCapacity());
            tag.putBoolean("CfnsAirStarved", cfns$airStarved);
            tag.putInt("CfnsAirReserve", DieselEngineAir.getReserve(self));
            tag.putInt("CfnsAirMaxReserve", DieselEngineAir.getMaxReserve());
            tag.putFloat("CfnsAirRate", cfns$airRate);
            tag.putFloat("CfnsCo2Rate", cfns$co2Rate);
        }
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void cfns$read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket) {
            cfns$clientEnabled = tag.getBoolean("CfnsCo2Enabled");
            cfns$clientCo2 = tag.getInt("CfnsCo2");
            cfns$clientCapacity = tag.getInt("CfnsCo2Capacity");
            cfns$co2Full = tag.getBoolean("CfnsCo2Blocked");
            cfns$clientAirRequired = tag.getBoolean("CfnsAirRequired");
            cfns$clientAir = tag.getInt("CfnsAir");
            cfns$clientAirCapacity = tag.getInt("CfnsAirCapacity");
            cfns$airStarved = tag.getBoolean("CfnsAirStarved");
            cfns$clientAirReserve = tag.getInt("CfnsAirReserve");
            cfns$clientAirMaxReserve = tag.getInt("CfnsAirMaxReserve");
            cfns$airRate = tag.getFloat("CfnsAirRate");
            cfns$co2Rate = tag.getFloat("CfnsCo2Rate");
            cfns$blocked = cfns$co2Full || cfns$airStarved;
        }
    }

    // ------------------------------------------------------------ Goggles

    @Inject(method = "addToGoggleTooltip", at = @At("RETURN"), cancellable = true)
    private void cfns$addCo2Tooltip(List<Component> tooltip, boolean isPlayerSneaking, CallbackInfoReturnable<Boolean> cir) {
        HugeDieselEngineBlockEntity self = cfns$self();
        int groupSize = self.getLevel() == null ? 1 : EngineGroup.size(self.getLevel(), self.getBlockPos());
        if (groupSize > 1) {
            CreateLang.builder()
                    .add(Component.translatable("create_flares_n_stuff.gui.goggles.diesel_engine.group", groupSize)
                            .withStyle(ChatFormatting.GRAY))
                    .forGoggles(tooltip);
            cir.setReturnValue(true);
        }
        if (!cfns$clientEnabled && !cfns$clientAirRequired) {
            return;
        }
        if (cfns$clientAirRequired) {
            DieselEngineAir.addTooltip(tooltip, cfns$clientAir, cfns$clientAirCapacity, cfns$airStarved, cfns$airRate,
                    cfns$clientAirReserve, cfns$clientAirMaxReserve);
        }
        if (cfns$clientEnabled) {
            DieselEngineCarbonDioxide.addTooltip(tooltip, cfns$clientCo2, cfns$clientCapacity, cfns$co2Full, cfns$co2Rate);
        }
        cir.setReturnValue(true);
    }
}
