package annina.render.bird;

import annina.SPBRevamped;
import annina.compat.modmenu.ConfigStuff;
import annina.render.IndirectDraw;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormatElement;
import net.minecraft.util.Identifier;
import org.joml.Vector4fc;

import static org.lwjgl.opengl.GL43C.*;

public class BirdRenderer {
    private static final Identifier shaderPath = Identifier.of(SPBRevamped.MOD_ID, "bird/bird");
    public static final Identifier computeShaderPath = Identifier.of(SPBRevamped.MOD_ID, "bird/compute/positions");

    private static final VertexFormat POSITION_NORMAL = VertexFormat.builder()
            .add("Position", VertexFormatElement.POSITION)
            .add("Normal", VertexFormatElement.NORMAL).skip(1).build();

    private final VertexBuffer vertexBuffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
    private final int indirectVbo = glGenBuffers();
    private final int visibleVbo = glGenBuffers();
    private int previousVbo = glGenBuffers();
    private int nextVbo = glGenBuffers();
    private final float[] planes = new float[24];
    private int birdCount;

    public BirdRenderer() {
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, POSITION_NORMAL);
        createBirdModel(builder);
        vertexBuffer.bind();
        vertexBuffer.upload(builder.end());
        VertexBuffer.unbind();

        glBindBuffer(GL_DRAW_INDIRECT_BUFFER, indirectVbo);
        glBufferData(GL_DRAW_INDIRECT_BUFFER, new int[]{VeilRenderSystem.getIndexCount(vertexBuffer), 0, 0, 0, 0}, GL_DYNAMIC_DRAW);
        glBindBuffer(GL_DRAW_INDIRECT_BUFFER, 0);
    }

    public void render() {
        // 沿用旧版 8×8 工作组实际覆盖的鸟数，不让质量档切换意外增加密度。
        int groups = (int) Math.sqrt(ConfigStuff.birdQuality.getBirdCount()) / 8;
        if (groups == 0 || FlockManager.getFlockCenters().size() != ConfigStuff.birdQuality.getFlockCount()) return;
        ShaderProgram compute = VeilRenderSystem.setShader(computeShaderPath);
        if (compute == null || !compute.isCompute()) return;

        int count = groups * groups * 64;
        boolean reset = birdCount != count;
        if (reset) {
            // std430 的每个 BirdData 含两个按 16 字节对齐的 vec3。首帧由计算着色器初始化。
            for (int buffer : new int[]{previousVbo, nextVbo, visibleVbo}) {
                glBindBuffer(GL_SHADER_STORAGE_BUFFER, buffer);
                glBufferData(GL_SHADER_STORAGE_BUFFER, (long) count * 8 * Float.BYTES, GL_DYNAMIC_DRAW);
            }
            glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);
        }

        var client = MinecraftClient.getInstance();
        int profile = ConfigStuff.renderProfile.ordinal();
        // 帧长以游戏刻计，按 60 FPS 时的原始速度换算。暂停和切出窗口时不追赶长帧。
        float dt = client.isPaused() ? 0f : Math.clamp(client.getRenderTickCounter().getLastFrameDuration() * 3f, 0f, 6f);
        compute.setFloat("StepScale", profile == 0 ? 1f : dt);
        compute.setInt("ResetBirds", reset ? 1 : 0);
        compute.setInt("NumOfInstances", count);
        compute.setInt("NeighborBudget", profile == 0 ? count : (profile == 1 ? 128 : 64));
        var frustum = VeilRenderSystem.getCullingFrustum();
        Vector4fc[] frustumPlanes = frustum.getPlanes();
        for (int i = 0; i < frustumPlanes.length; i++) {
            Vector4fc p = frustumPlanes[i];
            planes[i * 4] = p.x();
            planes[i * 4 + 1] = p.y();
            planes[i * 4 + 2] = p.z();
            planes[i * 4 + 3] = p.w();
        }
        var origin = frustum.getPosition();
        compute.setVector("FrustumOrigin", (float) origin.x(), (float) origin.y(), (float) origin.z());
        compute.setFloats("FrustumPlanes", planes);

        try {
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 0, previousVbo);
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 1, indirectVbo);
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 2, nextVbo);
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 3, visibleVbo);
            // 仅重置间接命令中的实例数，避免在渲染线程映射仍在被 GPU 使用的命令。
            glBindBuffer(GL_DRAW_INDIRECT_BUFFER, indirectVbo);
            IndirectDraw.resetInstanceCount();
            compute.bind();
            glDispatchCompute(groups, groups, 1);
            glMemoryBarrier(GL_SHADER_STORAGE_BARRIER_BIT | GL_COMMAND_BARRIER_BIT | GL_BUFFER_UPDATE_BARRIER_BIT);
            birdCount = count;
            int old = previousVbo;
            previousVbo = nextVbo;
            nextVbo = old;
        } finally {
            ShaderProgram.unbind();
            glBindBuffer(GL_DRAW_INDIRECT_BUFFER, 0);
            for (int i = 0; i < 4; i++) glBindBufferBase(GL_SHADER_STORAGE_BUFFER, i, 0);
        }

        ShaderProgram shader = VeilRenderSystem.setShader(shaderPath);
        if (shader == null) return;
        try {
            shader.setInt("NumOfInstances", count);
            vertexBuffer.bind();
            glBindBuffer(GL_DRAW_INDIRECT_BUFFER, indirectVbo);
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 0, visibleVbo);
            shader.bind();
            VeilRenderSystem.drawIndirect(vertexBuffer, 0L, 1, 20);
        } finally {
            ShaderProgram.unbind();
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 0, 0);
            glBindBuffer(GL_DRAW_INDIRECT_BUFFER, 0);
            VertexBuffer.unbind();
        }
    }

    private static void createBirdModel(BufferBuilder bufferBuilder) {
        // Front face
        bufferBuilder.vertex(0.000000f, 0.000000f, -1.000000f).normal(0.8402f, 0.2425f, -0.4851f); // v1
        bufferBuilder.vertex(0.000000f, 2.000000f, 0.000000f).normal(0.8402f, 0.2425f, -0.4851f); // v4
        bufferBuilder.vertex(0.866025f, 0.000000f, 0.500000f).normal(0.8402f, 0.2425f, -0.4851f); // v2

        // Bottom face
        bufferBuilder.vertex(0.000000f, 0.000000f, -1.000000f).normal(0.0000f, -1.0000f, 0.0000f); // v1
        bufferBuilder.vertex(0.866025f, 0.000000f, 0.500000f).normal(0.0000f, -1.0000f, 0.0000f); // v2
        bufferBuilder.vertex(-0.866025f, 0.000000f, 0.500000f).normal(0.0000f, -1.0000f, 0.0000f); // v3

        // Right face
        bufferBuilder.vertex(0.866025f, 0.000000f, 0.500000f).normal(0.0000f, 0.2425f, 0.9701f); // v2
        bufferBuilder.vertex(0.000000f, 2.000000f, 0.000000f).normal(0.0000f, 0.2425f, 0.9701f); // v4
        bufferBuilder.vertex(-0.866025f, 0.000000f, 0.500000f).normal(0.0000f, 0.2425f, 0.9701f); // v3

        // Left face
        bufferBuilder.vertex(-0.866025f, 0.000000f, 0.500000f).normal(-0.8402f, 0.2425f, -0.4851f); // v3
        bufferBuilder.vertex(0.000000f, 2.000000f, 0.000000f).normal(-0.8402f, 0.2425f, -0.4851f); // v4
        bufferBuilder.vertex(0.000000f, 0.000000f, -1.000000f).normal(-0.8402f, 0.2425f, -0.4851f); // v1
    }

    public void close() {
        glDeleteBuffers(previousVbo);
        glDeleteBuffers(nextVbo);
        glDeleteBuffers(visibleVbo);
        glDeleteBuffers(indirectVbo);
        vertexBuffer.close();
    }
}
