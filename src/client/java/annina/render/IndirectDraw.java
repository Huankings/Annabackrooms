package annina.render;

import org.lwjgl.opengl.GL;
import java.nio.ByteBuffer;

import static org.lwjgl.opengl.GL43C.*;

public final class IndirectDraw {
    private static final int[] ZERO = {0};

    private IndirectDraw() {}

    /** 已绑定的 DrawElementsIndirectCommand 第 2 个 uint 是实例数。 */
    public static void resetInstanceCount() {
        // 3.3 上驱动可以单独提供计算着色器扩展，不能据此假定存在清缓冲扩展。
        if (GL.getCapabilities().glClearBufferSubData != 0) {
            glClearBufferSubData(GL_DRAW_INDIRECT_BUFFER, GL_R32UI, 4, 4, GL_RED_INTEGER, GL_UNSIGNED_INT, (ByteBuffer) null);
        } else {
            glBufferSubData(GL_DRAW_INDIRECT_BUFFER, 4, ZERO);
        }
    }
}
