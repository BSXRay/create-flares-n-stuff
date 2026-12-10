package com.createflaresnstuff.exhaust;

import java.util.List;
import java.util.Locale;

import com.createflaresnstuff.block.ExhaustBlock;
import com.createflaresnstuff.particle.exhaust.ExhaustSmokeParticleData;
import com.createflaresnstuff.registry.ModBlockEntities;
import com.createflaresnstuff.registry.ModFluids;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Abgasrohr: offenes Rohrende fuer Kohlenstoffdioxid. Nimmt alles an, was die Rohre liefern,
 * und laesst es sofort ab. Der Rauch wird mit dem Durchfluss immer dramatischer.
 */
public class ExhaustBlockEntity extends BlockEntity implements IHaveGoggleInformation {
    /** Wie lange der Rauch nach dem letzten CO2 noch weiterlaeuft (verhindert Flackern). */
    private static final int ACTIVE_HOLD_TICKS = 10;
    /** Ueber wie viele Ticks der Durchfluss gemittelt und zum Client geschickt wird. */
    private static final int SYNC_INTERVAL_TICKS = 10;
    /** Was ein Rohr pro Aufruf hoechstens anbieten darf; nur gegen Ueberlaeufe, praktisch unbegrenzt. */
    private static final int REPORTED_CAPACITY_MB = 1_000_000;

    private final IFluidHandler sink = new OpenEndHandler();

    private int activeTicksLeft;
    private long ventedThisTick;
    private long ventedSinceSync;
    private int syncTimer;
    /** Durchschnittlicher Ausstoss im letzten Sync-Fenster (Server). */
    private double ventedMbPerTick;

    /** Vom Server synchronisierter Durchfluss (Client). */
    private double clientVentedRate;

    public ExhaustBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.EXHAUST.get(), pos, state);
    }

    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        return sink;
    }

    /** Nimmt jede Menge CO2 an und laesst sie direkt ab. */
    private final class OpenEndHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return REPORTED_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.is(ModFluids.CARBON_DIOXIDE.get());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isFluidValid(0, resource)) {
                return 0;
            }
            if (action.execute()) {
                ventedThisTick += resource.getAmount();
            }
            return resource.getAmount();
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    // ---------------------------------------------------------------- Server

    public static void serverTick(Level level, BlockPos pos, BlockState state, ExhaustBlockEntity be) {
        long vented = be.ventedThisTick;
        be.ventedThisTick = 0;
        be.ventedSinceSync += vented;

        if (vented > 0) {
            be.activeTicksLeft = ACTIVE_HOLD_TICKS;
        } else if (be.activeTicksLeft > 0) {
            be.activeTicksLeft--;
        }

        boolean active = be.activeTicksLeft > 0;
        if (state.getValue(ExhaustBlock.ACTIVE) != active) {
            level.setBlock(pos, state.setValue(ExhaustBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }

        if (++be.syncTimer >= SYNC_INTERVAL_TICKS) {
            be.syncTimer = 0;
            double rate = be.ventedSinceSync / (double) SYNC_INTERVAL_TICKS;
            be.ventedSinceSync = 0;
            if (rate != be.ventedMbPerTick) {
                be.ventedMbPerTick = rate;
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    // ---------------------------------------------------------------- Client

    /**
     * Staerke ohne Obergrenze, waechst mit der Wurzel des Durchflusses: 20 mB/t = 1,
     * ~80 mB/t = 2, ~180 mB/t = 3, ~500 mB/t = 5, ~2000 mB/t = 10.
     */
    private static double intensityFor(double mbPerTick) {
        return Math.sqrt(Math.max(mbPerTick, 0.05) / 20.0);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, ExhaustBlockEntity be) {
        if (!state.getValue(ExhaustBlock.ACTIVE)) {
            return;
        }
        RandomSource random = level.random;
        Direction facing = state.getValue(ExhaustBlock.FACING);
        double dx = facing.getStepX();
        double dy = facing.getStepY();
        double dz = facing.getStepZ();

        double t = intensityFor(be.clientVentedRate);
        // Pulsieren wie Abgasstoesse; Amplitude begrenzt, damit der Strahl nie rueckwaerts laeuft
        double pulse = 1.0 + 0.25 * Math.sin((level.getGameTime() + pos.asLong()) * 0.9);

        // Austrittsoeffnung am Ende des Rohrs
        double x = pos.getX() + 0.5 + dx * 0.55;
        double y = pos.getY() + 0.5 + dy * 0.55;
        double z = pos.getZ() + 0.5 + dz * 0.55;

        // Groesse, Tempo, Menge und Lebensdauer wachsen alle mit dem Durchfluss
        float size = (float) (0.25 + 0.2 * t);
        float lifeScale = (float) (0.7 + 0.25 * t);
        // Bei wenig Durchfluss kommt der Rauch nur langsam heraus
        double baseSpeed = 0.015 + 0.1 * t;
        double spread = 0.015 + 0.015 * t;
        double mouth = 0.1 + 0.05 * t;

        // 1) Vanilla-Rauchstrahl: schnelle, feine Partikel direkt aus der Oeffnung
        int jetCount = randomCount(random, (0.6 + 2.0 * t) * pulse);
        for (int i = 0; i < jetCount; i++) {
            double speed = (0.02 + 0.13 * t) * pulse * (0.75 + random.nextDouble() * 0.5);
            level.addAlwaysVisibleParticle(t < 0.4 ? ParticleTypes.SMOKE : ParticleTypes.LARGE_SMOKE, true,
                    x + (random.nextDouble() - 0.5) * mouth,
                    y + (random.nextDouble() - 0.5) * mouth,
                    z + (random.nextDouble() - 0.5) * mouth,
                    dx * speed + (random.nextDouble() - 0.5) * spread * 1.5,
                    dy * speed + (random.nextDouble() - 0.5) * spread * 1.5 + 0.01,
                    dz * speed + (random.nextDouble() - 0.5) * spread * 1.5);
        }

        // 2) Dunkle, dichte Abgaswolken, die aufquellen und langsam aufsteigen
        int count = randomCount(random, (0.25 + 0.7 * t) * pulse);

        for (int i = 0; i < count; i++) {
            double speed = baseSpeed * pulse * (0.75 + random.nextDouble() * 0.5);
            float particleSize = size * (0.8f + random.nextFloat() * 0.4f);
            level.addAlwaysVisibleParticle(new ExhaustSmokeParticleData(particleSize, lifeScale), true,
                    x + (random.nextDouble() - 0.5) * mouth,
                    y + (random.nextDouble() - 0.5) * mouth,
                    z + (random.nextDouble() - 0.5) * mouth,
                    dx * speed + (random.nextDouble() - 0.5) * spread,
                    dy * speed + (random.nextDouble() - 0.5) * spread,
                    dz * speed + (random.nextDouble() - 0.5) * spread);
        }
    }

    /** Ganze Anzahl mit dem gegebenen Erwartungswert (Nachkommateil per Zufall). */
    private static int randomCount(RandomSource random, double expected) {
        int whole = (int) expected;
        return whole + (random.nextDouble() < expected - whole ? 1 : 0);
    }

    // ---------------------------------------------------------------- Goggles

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean venting = getBlockState().getValue(ExhaustBlock.ACTIVE);

        CreateLang.builder().add(Component.translatable("create_flares_n_stuff.gui.goggles.title.exhaust_stats"))
                .style(ChatFormatting.WHITE).forGoggles(tooltip);
        CreateLang.builder().add(Component.translatable("create_flares_n_stuff.gui.goggles.flare.status"))
                .text(": ")
                .add(Component.translatable(venting
                                ? "create_flares_n_stuff.gui.goggles.exhaust.status.venting"
                                : "create_flares_n_stuff.gui.goggles.exhaust.status.idle")
                        .withStyle(venting ? ChatFormatting.GREEN : ChatFormatting.GRAY))
                .forGoggles(tooltip);
        CreateLang.builder()
                .add(Component.translatable("create_flares_n_stuff.gui.goggles.exhaust.current_output"))
                .text(": ")
                .add(rate(clientVentedRate))
                .forGoggles(tooltip);
        return true;
    }

    private static Component rate(double mbPerTick) {
        String number = mbPerTick >= 10 || mbPerTick == Math.floor(mbPerTick)
                ? String.format(Locale.ROOT, "%.0f", mbPerTick)
                : String.format(Locale.ROOT, "%.1f", mbPerTick);
        return Component.literal(number).withStyle(ChatFormatting.AQUA)
                .append(Component.literal(" mB/t").withStyle(ChatFormatting.GRAY));
    }

    // ---------------------------------------------------------------- Sync

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putDouble("VentedRate", ventedMbPerTick);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        clientVentedRate = tag.getDouble("VentedRate");
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        clientVentedRate = packet.getTag().getDouble("VentedRate");
    }
}
