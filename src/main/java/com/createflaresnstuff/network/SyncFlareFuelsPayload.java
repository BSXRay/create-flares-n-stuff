package com.createflaresnstuff.network;

import com.createflaresnstuff.CreateFlaresNStuff;
import com.createflaresnstuff.flare.fuel.FlareFuelProperties;
import com.createflaresnstuff.flare.fuel.FlareFuelManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

/** Schickt die Treibstoff-Tabelle vom Server an die Clients (fuer Goggle-Status und Tank-Validierung). */
public record SyncFlareFuelsPayload(Map<ResourceLocation, FlareFuelProperties> fuels) implements CustomPacketPayload {
    public static final Type<SyncFlareFuelsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CreateFlaresNStuff.MODID, "sync_flare_fuels"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncFlareFuelsPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeMap(payload.fuels, FriendlyByteBuf::writeResourceLocation, (b, props) -> props.encode(b)),
            buf -> new SyncFlareFuelsPayload(
                    buf.readMap(FriendlyByteBuf::readResourceLocation, FlareFuelProperties::decode)));

    public static SyncFlareFuelsPayload create() {
        Map<ResourceLocation, FlareFuelProperties> fuels = new HashMap<>();
        FlareFuelManager.getFuelPropertiesMap().forEach((fluid, props) ->
                fuels.put(BuiltInRegistries.FLUID.getKey(fluid), props));
        return new SyncFlareFuelsPayload(fuels);
    }

    public static void handle(SyncFlareFuelsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> FlareFuelManager.updateClient(payload.fuels));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
