package moriz.orangesunshine.client.render;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

/**
 * The rift draws into {@code entityTranslucent} and {@code entityTranslucentEmissive} buffers.
 * Both use {@link DefaultVertexFormat#NEW_ENTITY}, and a {@link BufferBuilder} throws
 * "Missing elements in vertex" when a vertex leaves out one of its elements (overlay, normal).
 */
class RealityRiftEntityRendererTest {
    @Test
    void lightsWriteCompleteEntityVertices() {
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(1 << 16)) {
            BufferBuilder buffer = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            RealityRiftEntityRenderer.renderLightsScreen(new PoseStack().last(), buffer, 0, 0, 100, 1, 0xffffffff, 20);
            try (MeshData mesh = buffer.build()) {
                assertNotNull(mesh, "the lights emit vertices");
            }
        }
    }

    @Test
    void centerWritesCompleteEntityVerticesAroundThePoseOrigin() {
        PoseStack poses = new PoseStack();
        poses.translate(10, 20, 30);
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(1 << 12)) {
            BufferBuilder buffer = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
            float[] max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
            RealityRiftEntityRenderer.renderCenter(poses.last(), new BoundsRecorder(buffer, min, max), new Quaternionf());
            try (MeshData mesh = buffer.build()) {
                assertNotNull(mesh, "the center emits a quad");
            }
            // A 5 x 5 quad centred on the pose origin, so every corner is within 2.5 of (10, 20, 30).
            float[] origin = {10, 20, 30};
            for (int axis = 0; axis < 3; axis++) {
                assertTrue(min[axis] >= origin[axis] - 2.5F - 1e-4F && max[axis] <= origin[axis] + 2.5F + 1e-4F,
                        "axis " + axis + " spans " + min[axis] + ".." + max[axis]);
            }
        }
    }

    /** Passes every call to the buffer and records the bounds of the vertex positions. */
    private record BoundsRecorder(BufferBuilder buffer, float[] min, float[] max) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            float[] p = {x, y, z};
            for (int i = 0; i < 3; i++) {
                min[i] = Math.min(min[i], p[i]);
                max[i] = Math.max(max[i], p[i]);
            }
            buffer.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            buffer.setColor(r, g, b, a);
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            buffer.setColor(argb);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            buffer.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            buffer.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            buffer.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            buffer.setNormal(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            buffer.setLineWidth(width);
            return this;
        }
    }
}
