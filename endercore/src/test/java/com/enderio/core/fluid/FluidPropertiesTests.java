package com.enderio.core.fluid;

import com.enderio.core.common.fluid.FluidProperties;
import com.enderio.core.platform.neoforge.NeoForgePlatformFluids;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link FluidProperties} keeps NeoForge's defaults and maps one to one to a {@link FluidType} (phase 3c), so fluids
 * registered through {@code FluidDeferredRegister} behave as before on NeoForge.
 */
public class FluidPropertiesTests {

    @Test
    public void defaultsMatchNeoForge() {
        FluidType expected = new FluidType(FluidType.Properties.create());
        FluidType actual = new FluidType(NeoForgePlatformFluids.fluidTypeProperties(new FluidProperties()));
        assertSameAttributes(expected, actual);
    }

    @Test
    public void everyPropertyIsMapped() {
        FluidProperties properties = new FluidProperties()
            .lightLevel(5).density(-10).temperature(2000).viscosity(3000).rarity(Rarity.EPIC)
            .canPushEntity(false).canSwim(false).canDrown(false).fallDistanceModifier(0.25F).canExtinguish(true)
            .canConvertToSource(true).supportsBoating(true).canHydrate(true)
            .fillSound(SoundEvents.BUCKET_FILL_LAVA).emptySound(SoundEvents.BUCKET_EMPTY_LAVA)
            .descriptionId("fluid.test.name");
        FluidType expected = new FluidType(FluidType.Properties.create()
            .lightLevel(5).density(-10).temperature(2000).viscosity(3000).rarity(Rarity.EPIC)
            .canPushEntity(false).canSwim(false).canDrown(false).fallDistanceModifier(0.25F).canExtinguish(true)
            .canConvertToSource(true).supportsBoating(true).canHydrate(true)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA)
            .descriptionId("fluid.test.name"));
        FluidType actual = new FluidType(NeoForgePlatformFluids.fluidTypeProperties(properties));

        assertSameAttributes(expected, actual);
        assertEquals("fluid.test.name", actual.getDescriptionId());
        assertTrue(actual.isLighterThanAir());
        assertTrue(properties.isLighterThanAir());
    }

    @Test
    public void copyIsIndependent() {
        FluidProperties properties = new FluidProperties().density(1500);
        FluidProperties copy = properties.copy();
        properties.density(10);
        assertEquals(1500, copy.density());
        assertNull(copy.fillSound());
    }

    private static void assertSameAttributes(FluidType expected, FluidType actual) {
        assertEquals(expected.getLightLevel(), actual.getLightLevel(), "lightLevel");
        assertEquals(expected.getDensity(), actual.getDensity(), "density");
        assertEquals(expected.getTemperature(), actual.getTemperature(), "temperature");
        assertEquals(expected.getViscosity(), actual.getViscosity(), "viscosity");
        assertEquals(expected.getRarity(), actual.getRarity(), "rarity");
        assertEquals(expected.isLighterThanAir(), actual.isLighterThanAir(), "lighterThanAir");
        assertEquals(expected.canPushEntity(null), actual.canPushEntity(null), "canPushEntity");
        assertEquals(expected.canSwim(null), actual.canSwim(null), "canSwim");
        assertEquals(expected.getFallDistanceModifier(null), actual.getFallDistanceModifier(null), "fallDistance");
        assertEquals(expected.canExtinguish(null), actual.canExtinguish(null), "canExtinguish");
        assertEquals(expected.canHydrate((net.minecraft.world.entity.Entity) null), actual.canHydrate((net.minecraft.world.entity.Entity) null), "canHydrate");
        assertEquals(expected.getSound(SoundActions.BUCKET_FILL), actual.getSound(SoundActions.BUCKET_FILL), "fill");
        assertEquals(expected.getSound(SoundActions.BUCKET_EMPTY), actual.getSound(SoundActions.BUCKET_EMPTY), "empty");
    }
}
