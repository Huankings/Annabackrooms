package annina.render;

import foundry.veil.api.client.render.CameraMatrices;
import foundry.veil.api.client.render.VeilRenderSystem;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class PreviousUniforms {

    public static Matrix4f prevModelViewMat;
    public static Matrix4f prevProjMat;
    public static Vector3f prevCameraPos;

    public static void update(){
        CameraMatrices matrices = VeilRenderSystem.renderer().getCameraMatrices();

        if (prevProjMat == null) {
            prevProjMat = new Matrix4f();
            prevModelViewMat = new Matrix4f();
            prevCameraPos = new Vector3f();
        }
        prevProjMat.set(matrices.getProjectionMatrix());
        prevModelViewMat.set(matrices.getViewMatrix());
        prevCameraPos.set(matrices.getCameraPosition());
    }

    public static void reset() {
        // 离层、重载和重新开启录像后，第一帧没有能用于运动估计的历史画面。
        prevProjMat = prevModelViewMat = null;
        prevCameraPos = null;
    }

}
