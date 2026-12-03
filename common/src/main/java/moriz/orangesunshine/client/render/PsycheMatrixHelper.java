package moriz.orangesunshine.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;

import org.joml.*;

public interface PsycheMatrixHelper {
    private static Matrix4f getProjectionMatrix(Camera camera) {
        return new Matrix4f().rotate(new Quaternionf(camera.rotation()).invert());
    }

    private static Vector3f projectPointView(Camera camera, Vector3f point) {
        return to3F(getProjectionMatrix(camera).transform(new Vector4f(point, 1)));
    }

    static Vector3f projectPointCurrentView(Vector3f point) {
        return projectPointView(Minecraft.getInstance().gameRenderer.getMainCamera(), point);
    }

    static Vector3f fromPolar(float angle, float distance) {
        return new Vector3f(
               -Mth.sin(angle) * distance,
                Mth.cos(angle) * distance,
                0
        );
    }

    static Vector3f to3F(Vector4f vector) {
        return new Vector3f(vector.x, vector.y, vector.z);
    }
}
