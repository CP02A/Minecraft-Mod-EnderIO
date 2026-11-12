package com.enderio.enderio.client.foundation.particle;

import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;

/**
 * Particle group for {@link RangeParticle}s. Vanilla's {@code QuadParticleGroup} culls quad particles by their centre
 * point, which hides the whole range box as soon as the machine in its centre is off screen. This group culls by the
 * particle's bounding box (the range box) instead.
 */
public class RangeParticleGroup extends ParticleGroup<RangeParticle> {

    // The name must be a valid identifier: Fabric API's ParticleGroupRegistry keys groups by Identifier.parse(name).
    public static final ParticleRenderType RENDER_TYPE = new ParticleRenderType("enderio:range", "EIOR");

    private final QuadParticleRenderState renderState = new QuadParticleRenderState();

    public RangeParticleGroup(ParticleEngine engine) {
        super(engine);
    }

    @Override
    public ParticleGroupRenderState extractRenderState(Frustum frustum, Camera camera, float partialTickTime) {
        for (RangeParticle particle : this.particles) {
            if (frustum.isVisible(particle.getBoundingBox())) {
                particle.extract(renderState, camera, partialTickTime);
            }
        }

        return renderState;
    }
}
