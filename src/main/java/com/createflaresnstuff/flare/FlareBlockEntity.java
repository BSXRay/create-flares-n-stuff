package com.createflaresnstuff.flare;

import com.createflaresnstuff.block.FlareBlock;
import com.createflaresnstuff.config.FlareConfig;
import com.createflaresnstuff.particle.plume.PlumeParticleData;
import com.createflaresnstuff.registry.ModBlockEntities;
import com.createflaresnstuff.flare.fuel.FlareFuelProperties;
import com.createflaresnstuff.flare.fuel.FlareFuelConsumptionMath;
import com.createflaresnstuff.flare.fuel.FlareFuelManager;
import com.createflaresnstuff.flare.fuel.FlareParticleType;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Flare: verbrennt ueberschuessigen Fluessigtreibstoff mit Flammen, Rauch, Licht und Geraeusch.
 * Tank-, Verbrauchs- und Partikel-Logik portiert aus AbstractThrusterBlockEntity/ThrusterBlockEntity
 * von Create Propulsion: Simulated (GPL-3.0-or-later). Schub, Multiblock, Oxidizer usw. sind entfernt.
 */
public class FlareBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final double EPSILON = 1e-5;
    private static final double PARTICLE_BROADCAST_RANGE_BLOCKS = 150.0d;
    private static final double PARTICLE_BROADCAST_PREFILTER_MARGIN_BLOCKS = 8.0d;
    public static final int STARTUP_DURATION_TICKS = 10;
    /** Langsam wie eine Flarestack-Flamme: ca. 2,5-2,7 Bloecke Feuer bei voller Leistung. */
    private static final float PARTICLE_VELOCITY = 0.95f;
    public static final double TARGET_PARTICLE_SPACING_BLOCKS = 0.05d;
    private static final double NOZZLE_OFFSET_FROM_CENTER = 0.95d;
    /** Plume startet direkt an der Blockkante (0,5 vom Zentrum) statt 0,95 weit draussen. */
    private static final double PLUME_START_OFFSET = -0.45d;
    private static final int TICK_RATE = 10;
    /** Flammenschaden: gleiche Masse wie die sichtbare Flamme bei voller Leistung. */
    private static final int FLAME_DAMAGE_INTERVAL_TICKS = 10;
    private static final double FLAME_LENGTH_BLOCKS = 2.6d;
    private static final double FLAME_HALF_WIDTH = 0.35d;
    private static final double FLAME_RISE_BLOCKS = 0.8d;

    public SmartFluidTankBehaviour tank;

    // Steuerung / Zustand
    protected int redstoneInput = 0;
    protected boolean isBurnDirty = false;
    protected boolean isDirty = false;

    // Treibstoff-Telemetrie
    protected double lastConsumedMbPerTick = 0.0d;
    protected double fuelDrainAccumulator = 0.0d;
    protected double pendingFuelDemandTicks = 0.0d;

    // Partikel-Trail
    @Nullable
    private Vec3 previousParticleNozzleWorld;
    @Nullable
    private Vec3 previousParticleExhaustWorld;
    private Vec3 previousParticleNozzleVelocity = Vec3.ZERO;
    private double particleEmissionCarry;

    // Ticking / Startup
    private int currentTick = 0;
    private int startupTicks = 0;
    private boolean wasOperational = false;
    private float fadePower = 0.0f;
    private long lastBurnUpdateGameTime = -1L;
    private int burnUpdateIntervalTicks = 10;

    public FlareBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public FlareBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.FLARE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        tank = SmartFluidTankBehaviour.single(this, FlareConfig.fuelTankCapacityMb());
        behaviours.add(tank);
        tank.getPrimaryHandler().setValidator(stack -> FlareFuelManager.getProperties(stack.getFluid()) != null);
    }

    @Override
    public void initialize() {
        super.initialize();
        if (!level.isClientSide) {
            setRedstonePower(level.getBestNeighborSignal(worldPosition));
        }
    }

    // ---------------------------------------------------------------- Steuerung

    public void setRedstonePower(int power) {
        if (redstoneInput == power) return;
        redstoneInput = power;
        isBurnDirty = true;
        setChanged();
        notifyUpdate();
    }

    public float getPower() {
        return redstoneInput / 15.0f;
    }

    protected boolean isPowered() {
        return getPower() > EPSILON;
    }

    public Direction getFacing() {
        BlockState state = getBlockState();
        return state.hasProperty(FlareBlock.FACING) ? state.getValue(FlareBlock.FACING) : Direction.NORTH;
    }

    // ---------------------------------------------------------------- Tick

    @Override
    public void tick() {
        if (isRemoved()) return;
        if (isDirty) {
            notifyUpdate();
            isDirty = false;
        }
        super.tick();
        if (level.isClientSide) return;

        boolean startupChanged = updateStartupState();
        sampleResourceDemandForTick();
        emitParticles((ServerLevel) level);
        updateFlareEffects();

        currentTick++;

        if (startupChanged || isBurnDirty || currentTick % TICK_RATE == 0) {
            updateBurnInterval();
            burnFuel();
        }
    }

    private boolean updateStartupState() {
        boolean hasPowerCommand = getPower() > EPSILON;
        boolean operational = hasPowerCommand && isWorking();
        int previousTicks = startupTicks;
        boolean previousOperational = wasOperational;
        float previousFadePower = fadePower;

        if (operational) {
            fadePower = getPower();
            if (wasOperational && startupTicks < STARTUP_DURATION_TICKS) {
                startupTicks++;
            }
        } else if (!hasPowerCommand && previousOperational) {
            // Ausgabe an der Abschaltflanke halten, danach ausblenden.
        } else if (!hasPowerCommand && startupTicks > 0 && isWorking()) {
            startupTicks--;
            if (startupTicks == 0) fadePower = 0.0f;
        } else {
            // Kein Treibstoff: kein Nachbrennen.
            startupTicks = 0;
            fadePower = 0.0f;
        }
        wasOperational = operational;

        boolean changed = previousTicks != startupTicks
                || previousOperational != operational
                || Math.abs(previousFadePower - fadePower) > 1.0e-4f;
        if (changed) {
            isBurnDirty = true;
            setChanged();
            notifyUpdate();
        }
        return changed;
    }

    private void updateBurnInterval() {
        long gameTime = level.getGameTime();
        if (lastBurnUpdateGameTime < 0L) {
            burnUpdateIntervalTicks = isStartingUp() ? 1 : 10;
        } else {
            burnUpdateIntervalTicks = (int) Math.max(1L, gameTime - lastBurnUpdateGameTime);
        }
        lastBurnUpdateGameTime = gameTime;
    }

    public float getStartupProgress() {
        return Mth.clamp((float) startupTicks / (float) STARTUP_DURATION_TICKS, 0.0f, 1.0f);
    }

    public boolean isStartingUp() {
        return wasOperational && startupTicks < STARTUP_DURATION_TICKS;
    }

    public boolean isFadingOut() {
        return !wasOperational && startupTicks > 0 && fadePower > EPSILON;
    }

    private float getEnvelopePower() {
        return wasOperational ? getPower() : fadePower;
    }

    public float getEffectiveThrottle() {
        return getEnvelopePower() * getStartupProgress();
    }

    /** Tatsaechlicher Brennanteil nach Startup. */
    public float getEffectiveBurnPercentage() {
        return getEnvelopePower() * getStartupProgress();
    }

    // ---------------------------------------------------------------- Treibstoff

    protected boolean isWorking() {
        return validFluid();
    }

    public FluidStack fluidStack() {
        return tank.getPrimaryHandler().getFluid();
    }

    public boolean validFluid() {
        if (fluidStack().isEmpty()) return false;
        return FlareFuelManager.getProperties(fluidStack().getFluid()) != null;
    }

    @Nullable
    public FlareFuelProperties getFuelProperties(Fluid fluid) {
        return FlareFuelManager.getProperties(fluid);
    }

    protected void sampleResourceDemandForTick() {
        if (tank == null || !isWorking()) return;
        FlareFuelProperties properties = getFuelProperties(fluidStack().getFluid());
        if (properties == null) return;
        pendingFuelDemandTicks = FlareFuelConsumptionMath.accumulateDemand(
                pendingFuelDemandTicks,
                getEffectiveBurnPercentage(),
                FlareFuelManager.getBurnRate(fluidStack().getFluid())
        );
    }

    private int consumeFuelWithAccumulator(double requestedAmount) {
        if (requestedAmount <= 0.0d) return 0;
        double total = fuelDrainAccumulator + requestedAmount;
        int toConsume = (int) Math.floor(total);
        fuelDrainAccumulator = total - toConsume;
        return Math.max(0, toConsume);
    }

    /** Verbrennt den in den letzten Ticks angesammelten Treibstoffbedarf. */
    protected void burnFuel() {
        final double prevConsumedMbPerTick = lastConsumedMbPerTick;
        final int prevFuelAmount = tank.getPrimaryHandler().getFluidAmount();
        final double sampledFuelDemand = pendingFuelDemandTicks;
        pendingFuelDemandTicks = 0.0d;
        lastConsumedMbPerTick = 0.0d;
        if (isWorking() && getEffectiveBurnPercentage() > 0) {
            double requestedConsumption = FlareFuelConsumptionMath.requestedFuel(
                    FlareConfig.fuelMbPerTickAtFullPower(), sampledFuelDemand);
            int consumption = consumeFuelWithAccumulator(requestedConsumption);
            FluidStack drained = tank.getPrimaryHandler().drain(consumption, IFluidHandler.FluidAction.EXECUTE);
            lastConsumedMbPerTick = (double) drained.getAmount() / (double) burnUpdateIntervalTicks;
        }
        if (Math.abs(lastConsumedMbPerTick - prevConsumedMbPerTick) > 1e-4d
                || tank.getPrimaryHandler().getFluidAmount() != prevFuelAmount) {
            setChanged();
            notifyUpdate();
        }
        isBurnDirty = false;
    }

    // ---------------------------------------------------------------- Duese

    public Vec3 getExhaustDirection() {
        Direction exhaust = getFacing().getOpposite();
        return new Vec3(exhaust.getStepX(), exhaust.getStepY(), exhaust.getStepZ());
    }

    public Vec3 getNozzlePosition() {
        return Vec3.atCenterOf(worldPosition).add(getExhaustDirection().scale(NOZZLE_OFFSET_FROM_CENTER));
    }

    // ---------------------------------------------------------------- Partikel

    private boolean shouldEmitPlume() {
        if (getPower() <= 0.0f && !isFadingOut()) return false;
        if (!validFluid()) return false;
        FlareFuelProperties properties = getFuelProperties(fluidStack().getFluid());
        return properties != null && properties.particleType() != FlareParticleType.NONE;
    }

    protected ParticleOptions createParticleOptions() {
        FlareFuelProperties properties = getFuelProperties(fluidStack().getFluid());
        if (properties == null) {
            return new PlumeParticleData();
        }
        FlareFuelProperties resolved = properties;
        boolean canResolveFluidTint = !(level instanceof ServerLevel serverLevel && serverLevel.getServer().isDedicatedServer());
        if (properties.useFluidColor() && canResolveFluidTint) {
            int color = IClientFluidTypeExtensions.of(fluidStack().getFluid()).getTintColor(fluidStack()) & 0xFFFFFF;
            resolved = new FlareFuelProperties(properties.consumptionMultiplier(),
                    properties.particleType(), properties.overrideTextures(), color, properties.useFluidColor());
        }
        return resolved.particleType().createParticleOptions(resolved);
    }

    private void emitParticles(ServerLevel serverLevel) {
        // Duese jeden Tick abtasten (auch im Leerlauf), damit keine alte Verschiebung haengen bleibt.
        Vec3 worldNozzlePosition = getNozzlePosition().add(getExhaustDirection().scale(PLUME_START_OFFSET));
        Vec3 nozzleVelocity = previousParticleNozzleWorld == null
                ? Vec3.ZERO
                : worldNozzlePosition.subtract(previousParticleNozzleWorld);
        Vec3 worldExhaustDirection = getExhaustDirection().normalize();

        Vec3 oldNozzlePosition = previousParticleNozzleWorld;
        Vec3 oldExhaustDirection = previousParticleExhaustWorld;
        Vec3 oldNozzleVelocity = previousParticleNozzleVelocity;
        previousParticleNozzleWorld = worldNozzlePosition;
        previousParticleExhaustWorld = worldExhaustDirection;
        previousParticleNozzleVelocity = nozzleVelocity;

        if (!shouldEmitPlume()) return;
        float power = getEffectiveThrottle();
        if (power <= EPSILON) return;

        double broadcastRange = PARTICLE_BROADCAST_RANGE_BLOCKS;
        double maxDistSq = broadcastRange * broadcastRange;
        double prefilterRange = broadcastRange + PARTICLE_BROADCAST_PREFILTER_MARGIN_BLOCKS;
        double prefilterDistSq = prefilterRange * prefilterRange;
        List<ServerPlayer> particleViewers = new ArrayList<>();
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(worldNozzlePosition.x, worldNozzlePosition.y, worldNozzlePosition.z) <= prefilterDistSq) {
                particleViewers.add(player);
            }
        }
        if (particleViewers.isEmpty()) return;

        float emissionScale = (float) Math.max(power, EPSILON);
        Vec3 particleVelocity = worldExhaustDirection.scale(PARTICLE_VELOCITY * emissionScale);
        double speedPerTick = particleVelocity.length();
        ParticleOptions baseParticleData = withStartupProgress(createParticleOptions(), getStartupProgress());
        double density = speedPerTick / TARGET_PARTICLE_SPACING_BLOCKS * startupDensityScale(baseParticleData);
        int particleCap = Math.max(0, FlareConfig.clientParticlesPerTick());
        PlumeTrailMath.EmissionBudget budget = PlumeTrailMath.emissionBudget(density, particleEmissionCarry, particleCap);
        int particlesToSpawn = budget.count();
        particleEmissionCarry = budget.carry();
        if (particlesToSpawn == 0) return;

        for (int i = 0; i < particlesToSpawn; i++) {
            double sampleT = oldNozzlePosition == null || oldExhaustDirection == null
                    ? 1.0d
                    : (i + 0.5d) / particlesToSpawn;
            Vec3 sampleDirection = oldExhaustDirection == null
                    ? worldExhaustDirection
                    : PlumeTrailMath.slerpDirection(oldExhaustDirection, worldExhaustDirection, sampleT);
            Vec3 sampleVelocity = oldNozzlePosition == null
                    ? nozzleVelocity
                    : oldNozzleVelocity.lerp(nozzleVelocity, sampleT);
            Vec3 samplePosition = oldNozzlePosition == null
                    ? worldNozzlePosition
                    : PlumeTrailMath.hermite(oldNozzlePosition, oldNozzleVelocity, worldNozzlePosition, nozzleVelocity, sampleT);

            // Historische Sub-Tick-Samples auf den aktuellen Tick vorziehen.
            double sampleAge = 1.0d - sampleT;
            double visualExhaustStep = speedPerTick * 0.144d;
            samplePosition = samplePosition.add(sampleVelocity.scale(sampleAge))
                    .add(sampleDirection.scale(visualExhaustStep * sampleAge));

            ParticleOptions particleData = withMotion(baseParticleData, sampleVelocity);
            Vec3 v = sampleDirection.scale(speedPerTick);
            for (ServerPlayer player : particleViewers) {
                if (player.distanceToSqr(samplePosition.x, samplePosition.y, samplePosition.z) > maxDistSq) continue;
                serverLevel.sendParticles(player, particleData, true,
                        samplePosition.x, samplePosition.y, samplePosition.z,
                        0, v.x, v.y, v.z, 1.0);
            }
        }
    }

    /** Block leuchten lassen und Flare-Geraeusche abspielen, solange Feuer kommt. */
    private void updateFlareEffects() {
        boolean burning = shouldEmitPlume() && getEffectiveThrottle() > EPSILON;
        BlockState state = getBlockState();
        if (state.hasProperty(FlareBlock.LIT) && state.getValue(FlareBlock.LIT) != burning) {
            level.setBlock(worldPosition, state.setValue(FlareBlock.LIT, burning), Block.UPDATE_ALL);
        }
        if (!burning) return;
        if (currentTick % FLAME_DAMAGE_INTERVAL_TICKS == 0) {
            hurtEntitiesInFlame();
        }
        Vec3 nozzle = getNozzlePosition();
        float volume = 0.6f + getEffectiveThrottle() * 0.6f;
        if (level.random.nextInt(18) == 0) {
            level.playSound(null, nozzle.x, nozzle.y, nozzle.z, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS,
                    volume, 0.6f + level.random.nextFloat() * 0.3f);
        }
        if (level.random.nextInt(30) == 0) {
            level.playSound(null, nozzle.x, nozzle.y, nozzle.z, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS,
                    volume, 0.8f + level.random.nextFloat() * 0.2f);
        }
    }

    /** Bereich, den die sichtbare Flamme ungefaehr ausfuellt (gerade nach hinten, bei seitlichen Flares nach oben erweitert). */
    public AABB getFlameBounds() {
        Vec3 dir = getExhaustDirection();
        float throttle = getEffectiveThrottle();
        Vec3 start = Vec3.atCenterOf(worldPosition).add(dir.scale(0.5d));
        Vec3 tip = start.add(dir.scale(FLAME_LENGTH_BLOCKS * throttle));
        AABB box = new AABB(start, tip).inflate(
                dir.x != 0 ? 0.0d : FLAME_HALF_WIDTH,
                dir.y != 0 ? 0.0d : FLAME_HALF_WIDTH,
                dir.z != 0 ? 0.0d : FLAME_HALF_WIDTH);
        if (dir.y < 0.5d) {
            // Die Flamme biegt sich durch den Auftrieb nach oben
            box = box.expandTowards(0.0d, FLAME_RISE_BLOCKS * throttle, 0.0d);
        }
        return box;
    }

    /** Wesen in der Flamme nehmen Feuerschaden und fangen Feuer. Feuerresistente Wesen und Creative bleiben verschont. */
    private void hurtEntitiesInFlame() {
        if (!FlareConfig.flameDamageEnabled()) return;
        float throttle = getEffectiveThrottle();
        float damage = (float) (FlareConfig.flameDamage() * throttle);
        int fireTicks = FlareConfig.flameFireSeconds() * 20;
        if (damage <= 0.0f && fireTicks <= 0) return;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, getFlameBounds(),
                e -> e.isAlive() && !e.isSpectator())) {
            if (fireTicks > 0 && !entity.fireImmune()) {
                entity.setRemainingFireTicks(Math.max(entity.getRemainingFireTicks(), fireTicks));
            }
            if (damage > 0.0f) {
                entity.hurt(level.damageSources().inFire(), damage);
            }
        }
    }

    private ParticleOptions withStartupProgress(ParticleOptions particle, float progress) {
        if (!isStartingUp()) return particle;
        if (particle instanceof PlumeParticleData plume) {
            return new PlumeParticleData(plume.overrideTextures(), plume.overrideColor(), plume.overrideSize(), progress,
                    plume.inheritedVelocity(), plume.trailCoverage(), plume.source());
        }
        return particle;
    }

    private ParticleOptions withMotion(ParticleOptions particle, Vec3 velocity) {
        if (particle instanceof PlumeParticleData plume) {
            return new PlumeParticleData(plume.overrideTextures(), plume.overrideColor(), plume.overrideSize(),
                    plume.startupProgress(), velocity, 0.0f, worldPosition);
        }
        return particle;
    }

    private static double startupDensityScale(ParticleOptions particle) {
        if (particle instanceof PlumeParticleData plume && plume.startupProgress() != null) {
            return Mth.lerp(plume.startupProgress(), 2.8d, 1.0d);
        }
        return 1.0d;
    }

    // ---------------------------------------------------------------- Fluid-Capability

    /** Treibstoff kann nur von vorne (Seite in Blickrichtung) oder ohne Seite eingefuellt werden. */
    @Nullable
    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        if (tank == null) return null;
        if (side == null || side == getFacing()) {
            return tank.getPrimaryHandler();
        }
        return null;
    }

    // ---------------------------------------------------------------- Goggles

    protected LangBuilder getGoggleStatus() {
        if (fluidStack().isEmpty()) {
            return CreateLang.builder().add(Component.translatable("create_flares_n_stuff.gui.goggles.flare.status.no_fuel")).style(ChatFormatting.RED);
        } else if (!validFluid()) {
            return CreateLang.builder().add(Component.translatable("create_flares_n_stuff.gui.goggles.flare.status.wrong_fuel")).style(ChatFormatting.RED);
        } else if (!isPowered()) {
            return CreateLang.builder().add(Component.translatable("create_flares_n_stuff.gui.goggles.flare.status.not_powered")).style(ChatFormatting.GOLD);
        } else {
            return CreateLang.builder().add(Component.translatable("create_flares_n_stuff.gui.goggles.flare.status.working")).style(ChatFormatting.GREEN);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.builder().add(Component.translatable("create_flares_n_stuff.gui.goggles.title.flare_stats"))
                .style(ChatFormatting.WHITE).forGoggles(tooltip);
        CreateLang.builder().add(Component.translatable("create_flares_n_stuff.gui.goggles.flare.status"))
                .text(": ").add(getGoggleStatus()).forGoggles(tooltip);

        // Tank
        addFluidContainerTooltip(tooltip,
                Component.translatable("create_flares_n_stuff.gui.goggles.flare.fuel_label"),
                tank.getPrimaryHandler(), lastConsumedMbPerTick);
        return true;
    }

    private void addFluidContainerTooltip(List<Component> tooltip, Component label, IFluidHandler handler, double consumptionRate) {
        if (handler == null || handler.getTanks() <= 0) return;
        int capacity = handler.getTankCapacity(0);
        int amount = handler.getFluidInTank(0).getAmount();

        CreateLang.builder().add(label.copy()).style(ChatFormatting.WHITE).forGoggles(tooltip);
        CreateLang.builder()
                .add(Component.literal("  "))
                .add(Component.literal(Integer.toString(amount)).withStyle(ChatFormatting.AQUA))
                .add(Component.literal(" / ").withStyle(ChatFormatting.GRAY))
                .add(Component.literal(Integer.toString(capacity)).withStyle(ChatFormatting.AQUA))
                .add(Component.literal(" mB").withStyle(ChatFormatting.GRAY))
                .forGoggles(tooltip);
        CreateLang.builder()
                .add(Component.literal("  "))
                .add(Component.literal(String.format(Locale.ROOT, "%.1f", consumptionRate)).withStyle(ChatFormatting.AQUA))
                .add(Component.literal(" mB/t").withStyle(ChatFormatting.GRAY))
                .forGoggles(tooltip);
    }

    // ---------------------------------------------------------------- NBT

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        compound.putInt("currentTick", currentTick);
        compound.putInt("StartupTicks", startupTicks);
        compound.putBoolean("StartupOperational", wasOperational);
        compound.putFloat("StartupFadePower", fadePower);
        compound.putInt("RedstoneInput", redstoneInput);
        compound.putDouble("LastConsumedMbPerTick", lastConsumedMbPerTick);
        compound.putDouble("FuelDrainAccumulator", fuelDrainAccumulator);
        compound.putDouble("PendingFuelDemandTicks", pendingFuelDemandTicks);
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        currentTick = compound.getInt("currentTick");
        startupTicks = Mth.clamp(compound.getInt("StartupTicks"), 0, STARTUP_DURATION_TICKS);
        wasOperational = compound.getBoolean("StartupOperational");
        fadePower = Mth.clamp(compound.getFloat("StartupFadePower"), 0.0f, 1.0f);
        lastBurnUpdateGameTime = -1L;
        redstoneInput = compound.getInt("RedstoneInput");
        lastConsumedMbPerTick = compound.getDouble("LastConsumedMbPerTick");
        fuelDrainAccumulator = compound.getDouble("FuelDrainAccumulator");
        pendingFuelDemandTicks = compound.getDouble("PendingFuelDemandTicks");
    }
}
