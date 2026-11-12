package com.enderio.core.common.fluid;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Rarity;
import org.jetbrains.annotations.Nullable;

/**
 * Loader-neutral properties of a fluid registered with
 * {@link com.enderio.core.common.registries.FluidDeferredRegister FluidDeferredRegister}.
 * <p>
 * The physical properties use NeoForge's {@code FluidType.Properties} units and defaults (water-like: density 1000,
 * viscosity 1000, temperature 300 K), so the fluent setters read the same as before. The flow properties are those of
 * NeoForge's {@code BaseFlowingFluid.Properties}. Each platform maps them to its own fluid attributes: NeoForge to a
 * {@code FluidType}, Fabric to {@code FluidVariantAttributes} (viscosity divided by 200, so water stays 5).
 */
public final class FluidProperties {
    private @Nullable String descriptionId;
    private int lightLevel = 0;
    private int density = 1000;
    private int temperature = 300;
    private int viscosity = 1000;
    private Rarity rarity = Rarity.COMMON;
    private double motionScale = 0.014;
    private boolean canPushEntity = true;
    private boolean canSwim = true;
    private boolean canDrown = true;
    private float fallDistanceModifier = 0.5F;
    private boolean canExtinguish = false;
    private boolean canConvertToSource = false;
    private boolean supportsBoating = false;
    private boolean canHydrate = false;
    private @Nullable SoundEvent fillSound;
    private @Nullable SoundEvent emptySound;

    private int slopeFindDistance = 4;
    private int levelDecreasePerBlock = 1;
    private float explosionResistance = 1;
    private int tickRate = 5;

    public FluidProperties copy() {
        FluidProperties copy = new FluidProperties();
        copy.descriptionId = descriptionId;
        copy.lightLevel = lightLevel;
        copy.density = density;
        copy.temperature = temperature;
        copy.viscosity = viscosity;
        copy.rarity = rarity;
        copy.motionScale = motionScale;
        copy.canPushEntity = canPushEntity;
        copy.canSwim = canSwim;
        copy.canDrown = canDrown;
        copy.fallDistanceModifier = fallDistanceModifier;
        copy.canExtinguish = canExtinguish;
        copy.canConvertToSource = canConvertToSource;
        copy.supportsBoating = supportsBoating;
        copy.canHydrate = canHydrate;
        copy.fillSound = fillSound;
        copy.emptySound = emptySound;
        copy.slopeFindDistance = slopeFindDistance;
        copy.levelDecreasePerBlock = levelDecreasePerBlock;
        copy.explosionResistance = explosionResistance;
        copy.tickRate = tickRate;
        return copy;
    }

    // region Setters (fluent, same names as NeoForge's FluidType.Properties)

    /**
     * The translation key of the fluid's name. Default: {@code fluid_type.<namespace>.<name>}, as on NeoForge.
     */
    public FluidProperties descriptionId(String descriptionId) {
        this.descriptionId = descriptionId;
        return this;
    }

    public FluidProperties lightLevel(int lightLevel) {
        this.lightLevel = lightLevel;
        return this;
    }

    /**
     * Density in kg/m³ (water 1000). Zero or less means lighter than air.
     */
    public FluidProperties density(int density) {
        this.density = density;
        return this;
    }

    /**
     * Temperature in Kelvin (water 300).
     */
    public FluidProperties temperature(int temperature) {
        this.temperature = temperature;
        return this;
    }

    /**
     * Viscosity in NeoForge units (water 1000, lava 6000).
     */
    public FluidProperties viscosity(int viscosity) {
        this.viscosity = viscosity;
        return this;
    }

    public FluidProperties rarity(Rarity rarity) {
        this.rarity = rarity;
        return this;
    }

    public FluidProperties motionScale(double motionScale) {
        this.motionScale = motionScale;
        return this;
    }

    public FluidProperties canPushEntity(boolean canPushEntity) {
        this.canPushEntity = canPushEntity;
        return this;
    }

    public FluidProperties canSwim(boolean canSwim) {
        this.canSwim = canSwim;
        return this;
    }

    public FluidProperties canDrown(boolean canDrown) {
        this.canDrown = canDrown;
        return this;
    }

    public FluidProperties fallDistanceModifier(float fallDistanceModifier) {
        this.fallDistanceModifier = fallDistanceModifier;
        return this;
    }

    public FluidProperties canExtinguish(boolean canExtinguish) {
        this.canExtinguish = canExtinguish;
        return this;
    }

    public FluidProperties canConvertToSource(boolean canConvertToSource) {
        this.canConvertToSource = canConvertToSource;
        return this;
    }

    public FluidProperties supportsBoating(boolean supportsBoating) {
        this.supportsBoating = supportsBoating;
        return this;
    }

    public FluidProperties canHydrate(boolean canHydrate) {
        this.canHydrate = canHydrate;
        return this;
    }

    /**
     * Sound played when a bucket picks the fluid up. Default: none (the platform's default).
     */
    public FluidProperties fillSound(SoundEvent fillSound) {
        this.fillSound = fillSound;
        return this;
    }

    /**
     * Sound played when a bucket places the fluid. Default: none (the platform's default).
     */
    public FluidProperties emptySound(SoundEvent emptySound) {
        this.emptySound = emptySound;
        return this;
    }

    public FluidProperties slopeFindDistance(int slopeFindDistance) {
        this.slopeFindDistance = slopeFindDistance;
        return this;
    }

    public FluidProperties levelDecreasePerBlock(int levelDecreasePerBlock) {
        this.levelDecreasePerBlock = levelDecreasePerBlock;
        return this;
    }

    public FluidProperties explosionResistance(float explosionResistance) {
        this.explosionResistance = explosionResistance;
        return this;
    }

    public FluidProperties tickRate(int tickRate) {
        this.tickRate = tickRate;
        return this;
    }

    // endregion

    // region Getters

    public @Nullable String descriptionId() {
        return descriptionId;
    }

    public int lightLevel() {
        return lightLevel;
    }

    public int density() {
        return density;
    }

    public int temperature() {
        return temperature;
    }

    public int viscosity() {
        return viscosity;
    }

    public Rarity rarity() {
        return rarity;
    }

    public double motionScale() {
        return motionScale;
    }

    public boolean canPushEntity() {
        return canPushEntity;
    }

    public boolean canSwim() {
        return canSwim;
    }

    public boolean canDrown() {
        return canDrown;
    }

    public float fallDistanceModifier() {
        return fallDistanceModifier;
    }

    public boolean canExtinguish() {
        return canExtinguish;
    }

    public boolean canConvertToSource() {
        return canConvertToSource;
    }

    public boolean supportsBoating() {
        return supportsBoating;
    }

    public boolean canHydrate() {
        return canHydrate;
    }

    public @Nullable SoundEvent fillSound() {
        return fillSound;
    }

    public @Nullable SoundEvent emptySound() {
        return emptySound;
    }

    public int slopeFindDistance() {
        return slopeFindDistance;
    }

    public int levelDecreasePerBlock() {
        return levelDecreasePerBlock;
    }

    public float explosionResistance() {
        return explosionResistance;
    }

    public int tickRate() {
        return tickRate;
    }

    /**
     * NeoForge's {@code FluidType#isLighterThanAir}.
     */
    public boolean isLighterThanAir() {
        return density <= 0;
    }

    // endregion
}
