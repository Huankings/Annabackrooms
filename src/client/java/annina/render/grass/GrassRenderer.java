package annina.render.grass;

import com.mojang.blaze3d.systems.RenderSystem;
import annina.SPBRevamped;
import annina.SPBRevampedClient;
import annina.compat.modmenu.ConfigStuff;
import annina.render.IndirectDraw;
import annina.init.BackroomsLevels;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormatElement;
import net.minecraft.util.Identifier;
import org.joml.Vector4fc;

import static org.lwjgl.opengl.GL43C.*;

public class GrassRenderer {
    private static final Identifier shaderPath = Identifier.of(SPBRevamped.MOD_ID, "grass/grass");
    private static final Identifier windTexture = Identifier.of(SPBRevamped.MOD_ID, "textures/shaders/puddle_noise.png");
    private static final Identifier computeShaderPath = Identifier.of(SPBRevamped.MOD_ID, "grass/compute/positions");
    private static final VertexFormat POSITION_NORMAL = VertexFormat.builder()
            .add("Position", VertexFormatElement.POSITION)
            .add("Normal", VertexFormatElement.NORMAL).skip(1).build();

    private final VertexBuffer vertexBuffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
    private final int positionsVbo = glGenBuffers();
    private final int indirectVbo = glGenBuffers();
    private final float[] planes = new float[24];
    private int lastGrassCount;
    private int lastMeshResolution;
    private float lastHeight;

    public void render() {
        var quality = ConfigStuff.grassQuality;
        boolean station = SPBRevampedClient.isInLevel(BackroomsLevels.LEVEL324_BACKROOMS_LEVEL);
        float height = station ? 1.5f : 1f;
        updateBuffers(quality.getCount(), quality.getResolution(), height);

        ShaderProgram compute = VeilRenderSystem.setShader(computeShaderPath);
        if (compute == null || !compute.isCompute()) return;

        int side = (int) Math.sqrt(quality.getCount());
        compute.setInt("NumOfInstances", side);
        compute.setFloat("density", quality.getDensity());
        // 草地可独立于录像管线运行，切层当帧就应使用目标层的高度和道路掩码。
        compute.setInt("IsLevel324", station ? 1 : 0);
        Vector4fc[] frustum = VeilRenderSystem.getCullingFrustum().getPlanes();
        for (int i = 0; i < frustum.length; i++) {
            Vector4fc p = frustum[i];
            planes[i * 4] = p.x();
            planes[i * 4 + 1] = p.y();
            planes[i * 4 + 2] = p.z();
            planes[i * 4 + 3] = p.w();
        }
        compute.setFloats("FrustumPlanes", planes);

        // 复用当前位置的世界渲染目标。高度和风动共用同一噪声纹理，绘制结束恢复纹理槽。
        int previousTexture = RenderSystem.getShaderTexture(0);
        try {
            RenderSystem.setShaderTexture(0, windTexture);
            glBindBuffer(GL_DRAW_INDIRECT_BUFFER, indirectVbo);
            // GPU 只复位实例计数，索引数量等字段只在网格重建时更新。
            IndirectDraw.resetInstanceCount();
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 0, positionsVbo);
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 1, indirectVbo);

            compute.addSampler("WindNoise", RenderSystem.getShaderTexture(0));
            compute.bindSamplers(0);
            compute.bind();
            // 保留原来的 8×8 网格覆盖范围，避免画面边缘草地密度变化。
            glDispatchCompute(side / 8, side / 8, 1);
            glMemoryBarrier(GL_SHADER_STORAGE_BARRIER_BIT | GL_COMMAND_BARRIER_BIT | GL_BUFFER_UPDATE_BARRIER_BIT);
            ShaderProgram.unbind();
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 1, 0);

            ShaderProgram shader = VeilRenderSystem.setShader(shaderPath);
            if (shader == null) return;
            try {
                shader.setFloat("GameTime", RenderSystem.getShaderGameTime());
                shader.setFloat("grassHeight", height);
                shader.addSampler("WindNoise", RenderSystem.getShaderTexture(0));
                shader.bindSamplers(0);
                vertexBuffer.bind();
                shader.bind();
                VeilRenderSystem.drawIndirect(vertexBuffer, 0L, 1, 20);
            } finally {
                shader.clearSamplers();
                VertexBuffer.unbind();
            }
        } finally {
            ShaderProgram.unbind();
            compute.clearSamplers();
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 0, 0);
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 1, 0);
            glBindBuffer(GL_DRAW_INDIRECT_BUFFER, 0);
            RenderSystem.setShaderTexture(0, previousTexture);
        }
    }

    private void updateBuffers(int count, int resolution, float height) {
        if (count != lastGrassCount) {
            glBindBuffer(GL_SHADER_STORAGE_BUFFER, positionsVbo);
            glBufferData(GL_SHADER_STORAGE_BUFFER, (long) count * 4 * Float.BYTES, GL_DYNAMIC_DRAW);
            glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);
            lastGrassCount = count;
        }
        if (resolution == lastMeshResolution && height == lastHeight) return;

        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, POSITION_NORMAL);
        createGrassModel(builder, resolution, height);
        vertexBuffer.bind();
        vertexBuffer.upload(builder.end());
        VertexBuffer.unbind();
        glBindBuffer(GL_DRAW_INDIRECT_BUFFER, indirectVbo);
        glBufferData(GL_DRAW_INDIRECT_BUFFER, new int[]{VeilRenderSystem.getIndexCount(vertexBuffer), 0, 0, 0, 0}, GL_DYNAMIC_DRAW);
        glBindBuffer(GL_DRAW_INDIRECT_BUFFER, 0);
        lastMeshResolution = resolution;
        lastHeight = height;
    }

    private static void createGrassModel(BufferBuilder bufferBuilder, int segments, float height) {
        float xStep = 0.1f/segments;

        for(int i = 0; i < segments; i++){
            bufferBuilder.vertex(0.6f-xStep*(i+1),height/segments*(i+1),0).normal(0,0,1);
            bufferBuilder.vertex(0.4f+xStep*(i+1),height/segments*(i+1),0).normal(0,0,1);
            bufferBuilder.vertex(0.4f+xStep*(i),  height/segments*i,    0).normal(0,0,1);
            bufferBuilder.vertex(0.6f-xStep*(i),  height/segments*i,    0).normal(0,0,1);

            bufferBuilder.vertex(0.6f-xStep*(i),  height/segments*i,    0).normal(0,0,-1);
            bufferBuilder.vertex(0.4f+xStep*(i),  height/segments*i,    0).normal(0,0,-1);
            bufferBuilder.vertex(0.4f+xStep*(i+1),height/segments*(i+1),0).normal(0,0,-1);
            bufferBuilder.vertex(0.6f-xStep*(i+1),height/segments*(i+1),0).normal(0,0,-1);
        }
    }

    public void close(){
        glDeleteBuffers(this.positionsVbo);
        glDeleteBuffers(this.indirectVbo);
        this.vertexBuffer.close();
    }

}
