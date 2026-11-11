package com.enderio.enderio.client.foundation.particle;

import com.enderio.enderio.foundation.particle.RangeParticleData;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3fc;

/**
 * Translucent box showing the range of a machine. Each side of the box is one particle quad (the sides are squares),
 * added for both facings so it is visible from inside and outside.
 * <p>
 * Note: particles are culled by their centre point, so the box disappears when the machine is off screen.
 * TODO(26.3-client): consider rendering the range box as custom geometry instead to avoid that.
 */
public class RangeParticle extends SingleQuadParticle {

    private static final float OFFSET = 0.01f;

    private final int range;

    public RangeParticle(ClientLevel level, Vec3 pos, int range, String color, SpriteSet sprites) {
        super(level, pos.x, pos.y, pos.z, sprites.first());
        this.range = range;
        this.lifetime = 5;
        this.rCol = (float)Integer.parseInt(color.substring(0,2), 16) / 255;
        this.gCol = (float)Integer.parseInt(color.substring(2,4), 16) / 255;
        this.bCol = (float)Integer.parseInt(color.substring(4,6), 16) / 255;
        //Note: Vanilla discards pieces from particles that are under the alpha of 0.1, due to floating point differences
        // of float and double if we set this to 0.1F, then it ends up getting discarded, so we just set this to 0.11F
        alpha = 0.11F;
        this.gravity = 0;
        this.hasPhysics = false;
    }

    @Override
    public void extract(QuadParticleRenderState renderState, Camera camera, float partialTickTime) {
        Vec3 cameraPos = camera.position();
        float cx = (float) (Mth.lerp(partialTickTime, this.xo, this.x) - cameraPos.x()) + 0.5f;
        float cy = (float) (Mth.lerp(partialTickTime, this.yo, this.y) - cameraPos.y()) + 0.5f;
        float cz = (float) (Mth.lerp(partialTickTime, this.zo, this.z) - cameraPos.z()) + 0.5f;
        float halfSize = range + 0.5f + OFFSET;

        for (Direction face : Direction.values()) {
            Vector3fc normal = face.getUnitVec3f();
            float fx = cx + normal.x() * halfSize;
            float fy = cy + normal.y() * halfSize;
            float fz = cz + normal.z() * halfSize;

            addFace(renderState, new Quaternionf().rotationTo(0, 0, 1, normal.x(), normal.y(), normal.z()), fx, fy, fz,
                    halfSize);
            addFace(renderState, new Quaternionf().rotationTo(0, 0, 1, -normal.x(), -normal.y(), -normal.z()), fx, fy,
                    fz, halfSize);
        }
    }

    private void addFace(QuadParticleRenderState renderState, Quaternionf rotation, float x, float y, float z,
            float halfSize) {
        renderState.add(getLayer(), x, y, z, rotation.x, rotation.y, rotation.z, rotation.w, halfSize, getU0(), getU1(),
                getV0(), getV1(), net.minecraft.util.ARGB.colorFromFloat(alpha, rCol, gCol, bCol),
                LightCoordsUtil.FULL_BRIGHT);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<RangeParticleData> {

        private final SpriteSet spriteSet;

        public Provider(SpriteSet spriteSet) {
            this.spriteSet = spriteSet;
        }

        @Nullable
        @Override
        public Particle createParticle(RangeParticleData data, ClientLevel level, double x, double y, double z,
                double xSpeed, double ySpeed, double zSpeed, RandomSource random) {
            return new RangeParticle(level, new Vec3(x, y, z), data.range(), data.color(), spriteSet);
        }
    }
}
