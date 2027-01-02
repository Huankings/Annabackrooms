package annina;

import annina.block.client.renderer.FluorescentLightBlockEntityRenderer;
import annina.block.client.renderer.ThinFluorescentLightBlockEntityRenderer;
import annina.block.client.renderer.TinyFluorescentLightBlockEntityRenderer;
import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.PlayerComponent;
import annina.cca_stuff.WorldEvents;
import annina.compat.modmenu.ConfigDefinitions;
import annina.compat.modmenu.ConfigStuff;
import annina.entity.client.model.SmilerModel;
import annina.entity.client.renderer.SkinWalkerRenderer;
import annina.entity.client.appearance.SkinWalkerAppearance;
import annina.entity.client.renderer.InteriorMobRenderer;
import annina.entity.client.renderer.SmilerRenderer;
import annina.entity.client.renderer.WalkerRenderer;
import annina.init.*;
import annina.networking.InitializePackets;
import annina.networking.callbacks.ClientConnectionEvents;
import annina.render.*;
import annina.render.bird.BirdQuality;
import annina.render.bird.BirdRenderer;
import annina.render.bird.FlockManager;
import annina.render.camera.CameraShake;
import annina.render.camera.CutsceneManager;
import annina.render.grass.GrassRenderer;
import annina.render.gui.StaminaBar;
import annina.render.gui.MoodRenderer;
import annina.render.gui.TitleText;
import annina.render.pbr.BlockIdMap;
import annina.render.pbr.PbrRegistry;
import annina.util.TickTimer;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.BackroomsLevelWithLights;
import annina.world.levels.custom.Level0BackroomsLevel;
import annina.world.levels.custom.InfiniteGrassBackroomsLevel;
import annina.world.levels.custom.Level2BackroomsLevel;
import annina.world.levels.custom.PoolroomsBackroomsLevel;
import de.maxhenkel.voicechat.voice.client.ClientManager;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.VeilRenderer;
import foundry.veil.api.client.render.light.renderer.LightRenderer;
import foundry.veil.api.client.render.dynamicbuffer.DynamicBufferType;
import foundry.veil.api.client.render.post.PostPipeline;
import foundry.veil.api.client.render.post.PostProcessingManager;
import foundry.veil.api.client.render.shader.definition.ShaderPreDefinitions;
import foundry.veil.api.client.render.shader.program.MutableUniformAccess;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import foundry.veil.api.event.VeilRenderLevelStageEvent.Stage;
import foundry.veil.platform.VeilEventPlatform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.joml.*;

import java.util.List;
import java.util.Optional;
import java.util.Vector;

public class SPBRevampedClient implements ClientModInitializer {
    private GrassRenderer grassRenderer;
    private BirdRenderer birdRenderer;
    private static final CutsceneManager cutsceneManager = new CutsceneManager();
    private static final CameraShake cameraShake = new CameraShake();
    private final FlashlightRenderer flashlightRenderer = new FlashlightRenderer();

    private static final Identifier VHS_POST = Identifier.of(SPBRevamped.MOD_ID, "vhs");

    private static final Identifier SSAO = Identifier.of(SPBRevamped.MOD_ID, "vhs/ssao");
    private static final Identifier EVERYTHING_SHADER = Identifier.of(SPBRevamped.MOD_ID, "vhs/everything");
    private static final Identifier POST_VHS = Identifier.of(SPBRevamped.MOD_ID, "vhs/vhs_post");
    private static final Identifier MIXED_SHADER = Identifier.of(SPBRevamped.MOD_ID, "vhs/mixed");
    private static final Identifier GLITCH_SHADER = Identifier.of(SPBRevamped.MOD_ID, "vhs/glitch");
    private static final Identifier LIGHT_SHADER = Identifier.of(SPBRevamped.MOD_ID, "light/fluorescent_light");
    private static final Identifier[] TERRAIN_PROGRAMS = programs("sky", "warp_solid", "warp_player", "pbr/pbr");
    private static final Identifier[] POST_PROGRAMS = programs("vhs/mixed", "vhs/everything", "vhs/water",
            "vhs/light_cone", "vhs/ssao");
    private static final Matrix4f INVERSE_SHADOW = new Matrix4f();
    private static final Matrix4f SHADOW_PROJECTION = ShadowMapRenderer.createProjMat();
    private static Matrix4f sunView;
    private static float sunsetTime;
    private Vector3f[] flockCenters = new Vector3f[0];

    private static Identifier[] programs(String... names) {
        Identifier[] ids = new Identifier[names.length];
        for (int i = 0; i < names.length; i++) ids[i] = Identifier.of(SPBRevamped.MOD_ID, names[i]);
        return ids;
    }

    static boolean inBackrooms = false;
    public static boolean isLightning = false;
    public static Camera camera;
    public static Vector3f cameraBobOffset;

    private static int warpTick;
    public static boolean blackScreen;
    public static boolean youCantEscape;

    private static boolean shouldBeUnmuted = false;

    private static final Random random = Random.create();
    private static final Random random2 = Random.create(34563264);

    public static boolean shouldRenderWarp = false;

    @Override
    public void onInitializeClient() {
        VhsBlit.register();
        annina.entity.EntityClientInitializer.init();
        annina.clientWrapper.ClientWrapper.init();
        annina.networking.ClientPackets.register();
        HudRenderCallback.EVENT.register(new TitleText());
        HudRenderCallback.EVENT.register(new StaminaBar());
        MoodRenderer.register();

        // 由 Veil 注册自定义区块图层，保证区块缓冲池和渲染器同时可见。
        VeilEventPlatform.INSTANCE.onVeilRegisterBlockLayers(registry -> {
            registry.registerBlockLayer(RenderLayers.getPoolroomsSky());
            registry.registerBlockLayer(RenderLayers.getPbrLayer());
        });

        ModKeyBinds.initializeKeyBinds();

        FlockManager.init();

        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POOLROOMS_SKY_BLOCK, RenderLayers.getPoolroomsSky());

        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BOTTOM_TRIM, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_TEXT_1, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_TEXT_2, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_TEXT_3, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_TEXT_4, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_TEXT_5, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_TEXT_6, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_TEXT_7, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_TEXT_8, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_TEXT_99, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_ARROW_1, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_ARROW_2, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_ARROW_3, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_ARROW_4, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_SMALL_1, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_SMALL_2, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_DRAWING_DOOR, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WALL_DRAWING_WINDOW, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.RUG_1, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.RUG_2, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.RED_METAL_CASING, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WINDOW, RenderLayer.getTranslucent());
        BlockRenderLayerMap.INSTANCE.putBlock(InteriorBlocks.fixture("wet_puddle"), RenderLayer.getTranslucent());
        BlockRenderLayerMap.INSTANCE.putBlock(InteriorBlocks.fixture("tilted_surface"), RenderLayer.getTranslucent());

        BlockEntityRendererFactories.register(ModBlockEntities.FLUORESCENT_LIGHT_BLOCK_ENTITY, FluorescentLightBlockEntityRenderer::new);
        BlockEntityRendererFactories.register(ModBlockEntities.THIN_FLUORESCENT_LIGHT_BLOCK_ENTITY, ThinFluorescentLightBlockEntityRenderer::new);
        BlockEntityRendererFactories.register(ModBlockEntities.TINY_FLUORESCENT_LIGHT_BLOCK_ENTITY, TinyFluorescentLightBlockEntityRenderer::new);

        EntityRendererRegistry.register(ModEntities.SKIN_WALKER_ENTITY, SkinWalkerRenderer::new);
        EntityRendererRegistry.register(ModEntities.WALKER_ENTITY, WalkerRenderer::new);
        EntityRendererRegistry.register(ModEntities.SMILER_ENTITY, SmilerRenderer::new);
        EntityRendererRegistry.register(ModEntities.HOUND, ctx -> new InteriorMobRenderer<>(ctx, "hound", 1f, .39f));
        EntityRendererRegistry.register(ModEntities.FEMALE_DEATHMOTH,
                ctx -> new InteriorMobRenderer<>(ctx, "deathmoth_female", .43f * 16 / 36.52f, .09f));
        EntityRendererRegistry.register(ModEntities.MALE_DEATHMOTH,
                ctx -> new InteriorMobRenderer<>(ctx, "deathmoth_male", .33f * 16 / 38.62f, .07f));

        for (var species : annina.entity.deep.DeepSpecies.values()) {
            EntityRendererRegistry.register(species.type(), ctx -> new annina.entity.client.renderer.DeepMobRenderer(ctx, species));
        }
        annina.item.client.renderer.ExpeditionArmorRenderer.register();
        ClientTickEvents.END_CLIENT_TICK.register(annina.render.DeepAtmosphere::tick);

        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.SMILER, SmilerModel::getTexturedModelData);

        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return Identifier.of(SPBRevamped.MOD_ID, "after_resources");
            }

            @Override
            public void reload(ResourceManager manager) {
                SkinWalkerAppearance.clear();
                ShadowMapRenderer.invalidate();
                PreviousUniforms.reset();
                BlockIdMap.registerBlockID((blockIdMap) -> {
                    blockIdMap.put(ModBlocks.POOL_TILES, 18);
                    blockIdMap.put(ModBlocks.CEILINGLIGHT, 15);
                    blockIdMap.put(ModBlocks.EMERGENCY_LIGHT, 19);
                    blockIdMap.put(ModBlocks.POWER_POLE, 20);
                    blockIdMap.put(ModBlocks.PLASTIC, 22);
                    blockIdMap.put(ModBlocks.PILLAR, 22);
                    blockIdMap.put(ModBlocks.RED_METAL_CASING, 23);
                    blockIdMap.put(ModBlocks.POLE, 24);
                    blockIdMap.put(ModBlocks.WINDOW, 25);
                    blockIdMap.put(ModBlocks.FLOOR_TILING, 26);
                });

                PbrRegistry.registerPBR(ModBlocks.CARPET_BLOCK,      new PbrRegistry.PbrMaterial(false, 0.0f,1.25f, 1024));
                PbrRegistry.registerPBR(ModBlocks.CEILING_TILE,      new PbrRegistry.PbrMaterial(false, 0.0f,1.0f,  512));
                PbrRegistry.registerPBR(ModBlocks.GHOST_CEILING_TILE,new PbrRegistry.PbrMaterial(false, 0.0f,1.0f,  512));

                PbrRegistry.registerPBR(ModBlocks.CONCRETE_BLOCK_11, new PbrRegistry.PbrMaterial(true, 0.4f,8.0f,  1024));
                PbrRegistry.registerPBR(ModBlocks.BRICKS,            new PbrRegistry.PbrMaterial(true, 0.45f,5.0f,   2048));
                //PbrRegistry.registerPBR(ModBlocks.DIRT,             new PbrRegistry.PbrMaterial(true, 0.5f,3.0f,   128));
                PbrRegistry.registerPBR(ModBlocks.CHAINFENCE,        new PbrRegistry.PbrMaterial(true, 0.21f,2.8f,   1024));
                PbrRegistry.registerPBR(ModBlocks.WOODEN_CRATE,      new PbrRegistry.PbrMaterial(true, 0.9f, 1.0f,   1024));
                PbrRegistry.registerPBR(ModBlocks.ROAD,              new PbrRegistry.PbrMaterial(true, 0.37f,8.0f,   1024));
                PbrRegistry.registerPBR(ModBlocks.FLOOR_TILING,      new PbrRegistry.PbrMaterial(true, 0.37f,8.0f,   1024));
                PbrRegistry.registerPBR(ModBlocks.PAVEMENT,          new PbrRegistry.PbrMaterial(true, 0.37f,8.0f,   1024));

                // 仅完整六面建筑材料使用世界坐标平铺。柜门、铭牌与家具保留 Blockbench 导出的逐面 UV。
                InteriorBlocks.surfaces().forEach((block, material) -> {
                    if (material.resolution() > 0) {
                        PbrRegistry.registerPBR(block, new PbrRegistry.PbrMaterial(material.depth() > 0,
                                material.depth(), material.zoom(), material.resolution(), block == InteriorBlocks.hotelRunner));
                    }
                });
                BlockIdMap.init = false;

                if (System.getProperty("os.name").toLowerCase().contains("mac")) {
                    SPBRevamped.LOGGER.error("This mod is not compatible with MacOS. Please use Windows or Linux (wayland).");
                    MinecraftClient.getInstance().getToastManager().add(new SystemToast(SystemToast.Type.UNSECURE_SERVER_WARNING, Text.translatable("spb-revamped.compat.title"), Text.translatable("spb-revamped.compat.macos")));
                }
            }
        });

        VeilEventPlatform.INSTANCE.onVeilRenderLevelStage((stage, levelRenderer, bufferSource, poseStack, viewMatrix, projectionMatrix, renderTick, counter, camera, frustum) -> {
            float partialTicks = counter.getTickDelta(false);
            if (ShadowMapRenderer.isRenderingShadowMap()) return;
            if (camera != null) SPBRevampedClient.camera = camera;
            if (stage == Stage.AFTER_BLOCK_ENTITIES && shouldRenderCameraEffect() && isInLevel(BackroomsLevels.POOLROOMS_BACKROOMS_LEVEL)) {
                // 记录半透明水面绘制前的深度和颜色，用来计算折射与水下焦散。
                var opaque = VeilRenderSystem.renderer().getFramebufferManager().getFramebuffer(Identifier.of(SPBRevamped.MOD_ID, "opaque_scene"));
                if (opaque != null) {
                    int target = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING);
                    int source = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER_BINDING);
                    try {
                        foundry.veil.api.client.render.framebuffer.AdvancedFbo.getMainFramebuffer().resolveToAdvancedFbo(opaque,
                                org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT | org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, org.lwjgl.opengl.GL11.GL_NEAREST);
                    } finally {
                        org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER, target);
                        org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, source);
                    }
                }
            }
            if (stage == Stage.AFTER_SKY && MinecraftClient.getInstance().world != null) {
                World world = MinecraftClient.getInstance().world;
                var manager = VeilRenderSystem.renderer().getShaderManager();
                var level = getCurrentBackroomsLevel().orElse(null);
                boolean litHallway = level instanceof Level0BackroomsLevel level0
                        && level0.getLightState() == BackroomsLevelWithLights.LightState.ON;
                // 同一帧的地形、灯光和后处理共用相机与太阳快照，避免过渡时取到不同角度。
                prepareWorldUniforms(world);
                ShaderProgram fluorescent = manager.getShader(LIGHT_SHADER);
                if (fluorescent != null) fluorescent.setFloat("warAngle", getWarpTimer(world));
                for (Identifier id : TERRAIN_PROGRAMS) {
                    ShaderProgram program = manager.getShader(id);
                    if (program != null) {
                        applyWorldUniforms(program, world);
                        program.setInt("VanillaLighting", !shouldRenderCameraEffect() || level == null || level.hasVanillaLighting() ? 1 : 0);
                        // 通电的暗廊保留少量灯光漫反射，停电后退回原本的暗场。
                        program.setFloat("AmbientBrightness", world.getRegistryKey() == BackroomsLevels.LEVEL6_WORLD_KEY
                                && annina.render.DeepAtmosphere.inspection() ? .85f : litHallway ? 0.16f : 0.035f);
                    }
                }
            }

            MinecraftClient client = MinecraftClient.getInstance();
            World clientWorld = client.world;
            if (clientWorld != null) {
                if (stage == Stage.AFTER_SKY) {
                    boolean shadows = camera != null && ConfigStuff.enableShadows && shouldRenderCameraEffect();
                    if (shadows && clientWorld.getRegistryKey() == BackroomsLevels.POOLROOMS_WORLD_KEY) {
                        ShadowMapRenderer.renderShadowMap(camera, partialTicks, clientWorld);
                    } else if (shadows && !cutsceneManager.fall && clientWorld.getRegistryKey() == BackroomsLevels.LEVEL0_WORLD_KEY) {
                        ShadowMapRenderer.renderLevel0ShadowMap(camera, clientWorld);
                    } else {
                        ShadowMapRenderer.invalidate();
                    }
                }

                if (birdRenderer != null && (clientWorld.getRegistryKey() != BackroomsLevels.INFINITE_FIELD_WORLD_KEY
                        || ConfigStuff.birdQuality == BirdQuality.DISABLED)) {
                    birdRenderer.close();
                    birdRenderer = null;
                }
                if (clientWorld.getRegistryKey() == BackroomsLevels.INFINITE_FIELD_WORLD_KEY) {
                    if (VeilRenderSystem.computeSupported() && stage == Stage.AFTER_SOLID_BLOCKS) {
                        if (this.grassRenderer == null) {
                            this.grassRenderer = new GrassRenderer();
                        }

                        if (this.birdRenderer == null && ConfigStuff.birdQuality != BirdQuality.DISABLED) {
                            this.birdRenderer = new BirdRenderer();
                        }

                        this.grassRenderer.render();

                        if (this.birdRenderer != null && ConfigStuff.birdQuality != BirdQuality.DISABLED) {
                            ShaderProgram shader = VeilRenderSystem.renderer().getShaderManager().getShader(BirdRenderer.computeShaderPath);
                            if (shader != null) {
                                List<Vec3d> centers = FlockManager.getFlockCenters();
                                if (flockCenters.length != centers.size()) {
                                    flockCenters = new Vector3f[centers.size()];
                                    java.util.Arrays.setAll(flockCenters, i -> new Vector3f());
                                }
                                for (int i = 0; i < centers.size(); i++) {
                                    Vec3d v = centers.get(i);
                                    flockCenters[i].set((float) v.x, (float) v.y, (float) v.z);
                                }
                                if (flockCenters.length != 0) {
                                    shader.setVectors("FlockCenters", flockCenters);
                                    shader.setInt("FlockAmount", flockCenters.length);
                                    this.birdRenderer.render();
                                }
                            }
                        }
                    }
                } else if (clientWorld.getRegistryKey() == BackroomsLevels.LEVEL324_WORLD_KEY) {
                    if (VeilRenderSystem.computeSupported() && stage == Stage.AFTER_SOLID_BLOCKS) {
                        if (this.grassRenderer == null) {
                            this.grassRenderer = new GrassRenderer();
                        }

                        this.grassRenderer.render();
                    }
                } else if (this.grassRenderer != null) {
                    this.grassRenderer.close();
                    this.grassRenderer = null;
                }
            }

            //*Enable the VHS shader
            PostProcessingManager postProcessingManager = VeilRenderSystem.renderer().getPostProcessingManager();
            if (stage == Stage.AFTER_LEVEL) {
                //*Flashlight
                flashlightRenderer.renderFlashlightForEveryPlayer(partialTicks);

                PostPipeline Pipeline = postProcessingManager.getPipeline(VHS_POST);
                if (Pipeline != null) {
                    if (shouldRenderCameraEffect()) {
                        if(!postProcessingManager.isActive(VHS_POST)) {
                            postProcessingManager.add(VHS_POST);
                        }
                    } else if (postProcessingManager.isActive(VHS_POST)) {
                        postProcessingManager.remove(VHS_POST);
                        PreviousUniforms.reset();
                    }
                }

                if (client.player != null) {
                    if (clientWorld != null) {
                        PlayerComponent playerComponent = InitializeComponents.PLAYER.get(client.player);
                        WorldEvents events = InitializeComponents.EVENTS.get(clientWorld);
                        Entity activeSkinwalker = events.getActiveSkinwalkerTarget();

                        if (activeSkinwalker != null) {
                            Box box = activeSkinwalker.getVisibilityBoundingBox().expand(0.1);
                            boolean inFrustum = frustum.isVisible(box);

                            if (inFrustum && client.player.canSee(activeSkinwalker)) {
                                if (!playerComponent.canSeeActiveSkinWalkerTarget()) {
                                    playerComponent.setCanSeeActiveSkinWalkerTarget(true);

                                    ClientPlayNetworking.send(new InitializePackets.Visibility(true));
                                }
                            } else {
                                if (playerComponent.canSeeActiveSkinWalkerTarget()) {
                                    playerComponent.setCanSeeActiveSkinWalkerTarget(false);

                                    ClientPlayNetworking.send(new InitializePackets.Visibility(false));
                                }
                            }
                        }
                    }

                }
            }

        });

        VeilEventPlatform.INSTANCE.preVeilPostProcessing(((name, pipeline, context) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            PlayerEntity player = MinecraftClient.getInstance().player;
            VeilRenderer renderer = VeilRenderSystem.renderer();
            ShaderPreDefinitions definitions = renderer.getShaderDefinitions();

            if (!shouldRenderCameraEffect()) {
                if(definitions.getDefinition("WARP") != null) {
                    definitions.remove("WARP");
                }
            }

            if (player != null && client.world != null) {
                PlayerComponent playerComponent = InitializeComponents.PLAYER.get(player);

                if (VHS_POST.equals(name)) {
                    VhsBlit.prepare(client.world, playerComponent.getGlitchTimer());
                    for (Identifier id : POST_PROGRAMS) {
                        ShaderProgram pass = context.getShader(id);
                        if (pass != null) applyWorldUniforms(pass, client.world);
                    }
                    ShaderProgram shaderProgram = context.getShader(POST_VHS);
                    if (shaderProgram != null) {
                        if(youCantEscape) {
                            shaderProgram.setInt("youCantEscape", 1);
                        } else {
                            shaderProgram.setInt("youCantEscape", 0);
                        }

                        if (playerComponent.isBeingCaptured()) {
                            SkinwalkerJumpscare.render(shaderProgram);
                        } else {
                            shaderProgram.setInt("Jumpscare", 0);
                            shaderProgram.setInt("CreepyFace1", 0);
                            shaderProgram.setInt("CreepyFace2", 0);
                            shaderProgram.setVector("Rand", 0, 0);
                        }

                        if (PreviousUniforms.prevModelViewMat != null && PreviousUniforms.prevProjMat != null) {
                            shaderProgram.setMatrix("prevViewMat", PreviousUniforms.prevModelViewMat);
                            shaderProgram.setMatrix("prevProjMat", PreviousUniforms.prevProjMat);
                            shaderProgram.setVector("prevCameraPos", PreviousUniforms.prevCameraPos);
                        }

                        // 末段 VHS 独立于前面的世界着色器列表，每帧显式覆盖，离开海洋必须回到 -1。
                        shaderProgram.setFloat("SeaDepth", annina.render.DeepAtmosphere.depth(camera));
                        shaderProgram.setFloat("MotionBlurStrength", ConfigStuff.motionBlurStrength);
                        shaderProgram.setInt("RenderProfile", ConfigStuff.renderProfile.ordinal());
                        shaderProgram.setInt("HasHistory", PreviousUniforms.prevModelViewMat == null ? 0 : 1);
                        shaderProgram.setFloat("DistortionStrength", ConfigStuff.VHSDistortionMultiplier);
                    }

                    shaderProgram = context.getShader(SSAO);
                    if (shaderProgram != null) {
                        shaderProgram.setVectors("samples", SSAOSamples.getSSAOSamples());
                    }

                    shaderProgram = context.getShader(EVERYTHING_SHADER);
                    if (shaderProgram != null) {
                        if (client.world.getRegistryKey() == BackroomsLevels.LEVEL1_WORLD_KEY) {
                            shaderProgram.setInt("FogToggle", 1);
                        } else {
                            shaderProgram.setInt("FogToggle", 0);
                        }

                        if(blackScreen || (player.isInsideWall() && !getCutsceneManager().isPlaying) || playerComponent.isBeingReleased()) {
                            shaderProgram.setInt("blackScreen", 1);
                        } else {
                            shaderProgram.setInt("blackScreen", 0);
                        }

                        if (client.world.getRegistryKey() == BackroomsLevels.LEVEL1_WORLD_KEY) {
                            shaderProgram.setInt("TogglePuddles", 1);
                        } else {
                            shaderProgram.setInt("TogglePuddles", 0);
                        }

                        shaderProgram.setVector("shadowColor", PoolroomsDayCycle.getLightColor());
                    }

                    shaderProgram = context.getShader(MIXED_SHADER);
                    if (shaderProgram != null) {
                        shaderProgram.setVector("Rand", random.nextFloat() * 2.0f - 1.0f, random2.nextFloat() * 2.0f - 1.0f);

                        shaderProgram.setVector("shadowColor", PoolroomsDayCycle.getLightColor());

                        shaderProgram.setInt("isLightning", isLightning ? 1 : 0);

                    }

                    shaderProgram = context.getShader(GLITCH_SHADER);
                    if (shaderProgram != null) {
                        shaderProgram.setFloat("glitchTime", playerComponent.getGlitchTimer());
                    }

                }

                if (shouldRenderCameraEffect() && getCurrentBackroomsLevel().orElse(null) instanceof Level2BackroomsLevel level
                        && (level.isWarping() || !finishedWarp(client.world))) {
                    definitions.set("WARP", "1");
                } else {
                    definitions.remove("WARP");
                }

                // Veil 的单参数 set 会重复通知订阅者，传固定值避免每帧触发重编译。
                ConfigDefinitions.definitions.forEach((s, aBoolean) -> {
                    if(aBoolean.get()) {
                        definitions.set(s, "1");
                    } else {
                        definitions.remove(s);
                    }
                });

                BackroomsLevels.definitions.forEach((s, registryKey) -> {
                    if (client.world.getRegistryKey() == registryKey) {
                        definitions.set(s, "1");
                    } else {
                        definitions.remove(s);
                    }
                });

                if (VHS_POST.equals(name)) PreviousUniforms.update();
            }
        }));

        ClientPlayConnectionEvents.JOIN.register(((handler,sender, client) -> {
            annina.clientWrapper.ClientWrapper.clearLights();

            if (client.world != null) {
                HelpfulHintManager.sendMessages(client.player);

                //*Just in case it become unsynced
                BackroomsLevels.getLevel(client.world).ifPresent((backroomsLevel -> {
                    if (backroomsLevel instanceof PoolroomsBackroomsLevel poolroomsBackroomsLevel) {
                        PoolroomsDayCycle.dayTime = poolroomsBackroomsLevel.getTimeOfDay();
                    }
                }));

            }

        }));

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> {
            SkinWalkerAppearance.clear();
            ShadowMapRenderer.invalidate();
            PreviousUniforms.reset();
            annina.render.DeepAtmosphere.reset(client);
        });

        //*For some reason veil lights aren't removed when you leave the game
        ClientConnectionEvents.DISCONNECT.register(client -> {
            SkinWalkerAppearance.clear();
            annina.render.DeepAtmosphere.reset(client);
            ShadowMapRenderer.invalidate();
            PreviousUniforms.reset();
            camera = null;
            ClientPlayerEntity player = client.player;
            if (player != null) {
                PlayerComponent playerComponent = InitializeComponents.PLAYER.get(player);
                playerComponent.setFlashLightOn(false);
                flashlightRenderer.tryToRemoveFlashlight(player);

                playerComponent.setDoingCutscene(false);
            }

            annina.clientWrapper.ClientWrapper.clearLights();
            VeilRenderSystem.renderer().disableBuffers(VHS_POST);
            VeilRenderSystem.renderer().getPostProcessingManager().remove(VHS_POST);
            flashlightRenderer.clearFlashlights();
            warpTick = 0;
            SkinwalkerJumpscare.reset(client);
            cutsceneManager.reset(false);

            if(this.grassRenderer != null) {
                this.grassRenderer.close();
                this.grassRenderer = null;
            }

            if (this.birdRenderer != null) {
                this.birdRenderer.close();
                this.birdRenderer = null;
            }
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            cutsceneManager.reset(false);
            if (this.grassRenderer != null) {
                this.grassRenderer.close();
                this.grassRenderer = null;
            }

            if (this.birdRenderer != null) {
                this.birdRenderer.close();
                this.birdRenderer = null;
            }
        });

        ClientTickEvents.END_WORLD_TICK.register((client) ->{
            Vector<TickTimer> tickTimers = TickTimer.getAllInstances();
            if (!tickTimers.isEmpty()){
                for(TickTimer timer : tickTimers){
                    timer.addCurrentTick();
                }
            }

            // 统一按世界 tick 推进扭曲，避免帧率、多次采样或浮点误差改变事件时长。
            if (BackroomsLevels.getLevel(client).orElse(null) instanceof Level2BackroomsLevel level) {
                if (level.isWarping() || warpTick != 0) warpTick = (warpTick + 1) % 500;
                if (!level.isWarping() && warpTick == 250) warpTick = 0;
            } else {
                warpTick = 0;
            }

            //Fixes Minecraft spectating not loading chunks bug
            MinecraftClient client1 = MinecraftClient.getInstance();
            PlayerEntity player = client1.player;
            if (player != null) {
                if (player != client1.getCameraEntity() && client1.getCameraEntity() != null) {
                    Vec3d pos = client1.getCameraEntity().getPos();
                    player.setPosition(pos);
                }
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register((client) ->{
            if (cutsceneManager.isPlaying) {
                if (!ClientManager.getPlayerStateManager().isMuted()) {
                    shouldBeUnmuted = true;
                    ClientManager.getPlayerStateManager().setMuted(true);
                }
            } else if (shouldBeUnmuted) {
                ClientManager.getPlayerStateManager().setMuted(false);
                shouldBeUnmuted = false;
            }

            SkinwalkerJumpscare.tick(client);
            PlayerEntity playerClient = client.player;
            if (playerClient != null){
                //*Main Set in Backrooms
                setInBackrooms(BackroomsLevels.isInBackrooms(playerClient.getWorld().getRegistryKey()));

                if (client.world != null) {
                    VeilRenderer renderer = VeilRenderSystem.renderer();
                    LightRenderer lightRenderer = renderer.getLightRenderer();

                    // 新版 Veil 不再提供 opaque/transparent 延迟缓冲，后处理从动态附件采样。
                    if (shouldRenderCameraEffect()) {
                        renderer.enableBuffers(VHS_POST, DynamicBufferType.NORMAL, DynamicBufferType.ALBEDO, DynamicBufferType.DEBUG);
                    } else {
                        renderer.disableBuffers(VHS_POST);
                    }
                    if (shouldRenderCameraEffect() && isInBackrooms()) {
                        HelpfulHintManager.disableSuffocateHint();

                        lightRenderer.disableAmbientOcclusion();
                    } else {
                        lightRenderer.enableAmbientOcclusion();
                    }

                    getCurrentBackroomsLevel().ifPresent((backroomsLevel -> {
                        if ((backroomsLevel instanceof InfiniteGrassBackroomsLevel/* || backroomsLevel instanceof Level324Backroomslevel*/) && ConfigStuff.birdQuality != BirdQuality.DISABLED) {
                            FlockManager.tick();
                        }
                    }));
                }
            }
        });

    }

    public static void applyWorldUniforms(MutableUniformAccess access, World world) {
        if (cameraBobOffset != null) access.setVector("cameraBobOffset", cameraBobOffset);
        access.setFloat("sunsetTimer", sunsetTime);
        access.setInt("RenderProfile", ConfigStuff.renderProfile.ordinal());
        access.setInt("HasPoolShadow", ConfigStuff.enableShadows && ShadowMapRenderer.hasPoolShadow() ? 1 : 0);
        access.setInt("IsOceanRoom", world.getRegistryKey() == BackroomsLevels.LEVEL7_WORLD_KEY ? 1 : 0);
        access.setInt("IsKarst", world.getRegistryKey() == BackroomsLevels.LEVEL8_WORLD_KEY ? 1 : 0);
        access.setInt("HasPoolWater", world.getRegistryKey() == BackroomsLevels.POOLROOMS_WORLD_KEY ? 1 : 0);
        access.setInt("IsLevel324", world.getRegistryKey() == BackroomsLevels.LEVEL324_WORLD_KEY ? 1 : 0);
        access.setInt("IsInfiniteField", world.getRegistryKey() == BackroomsLevels.INFINITE_FIELD_WORLD_KEY ? 1 : 0);
        access.setFloat("warpAngle", getWarpTimer(world));
        if (sunView != null) {
            access.setMatrix("viewMatrix", sunView);
            access.setMatrix("IShadowViewMatrix", INVERSE_SHADOW);
            access.setMatrix("orthographMatrix", SHADOW_PROJECTION);
        }
    }

    private static void prepareWorldUniforms(World world) {
        sunsetTime = PoolroomsDayCycle.getDayTime(world);
        if (camera == null) return;
        Vec3d pos = camera.getPos();
        sunView = ShadowMapRenderer.createShadowModelView(pos.x, pos.y, pos.z, world, true).peek().getPositionMatrix();
        sunView.invert(INVERSE_SHADOW);
    }

    public static float getWarpTimer(World world) {
        if (world.getRegistryKey() != BackroomsLevels.LEVEL2_WORLD_KEY) return 0f;
        return warpTick * (float) (java.lang.Math.PI / 50000.0);
    }

    public static boolean finishedWarp(World world) {
        return world.getRegistryKey() != BackroomsLevels.LEVEL2_WORLD_KEY || warpTick == 0;
    }

    public static void sendComponentSyncPacket(boolean writeBoolean, String component) {
        ClientPlayNetworking.send(new InitializePackets.Component(component, writeBoolean));
    }

    public static boolean isInBackrooms() {
        return inBackrooms;
    }

    public static boolean shouldRenderCameraEffect() {
        return (!isInBackrooms() && ConfigStuff.enableVhsEffect) || (isInBackrooms() && ConfigStuff.enableVhsEffectInTheBackrooms);
    }

    public static void setInBackrooms(boolean inBackrooms) {
        SPBRevampedClient.inBackrooms = inBackrooms;
    }

    public static CutsceneManager getCutsceneManager() {
        return cutsceneManager;
    }

    public static CameraShake getCameraShake() {
        return cameraShake;
    }

    public static Optional<BackroomsLevel> getCurrentBackroomsLevel() {
        return BackroomsLevels.getLevel(MinecraftClient.getInstance().world);
    }

    public static boolean isInLevel(BackroomsLevel level) {
        if (MinecraftClient.getInstance().world == null) {
            return false;
        }

        return BackroomsLevels.isInBackroomsLevel(MinecraftClient.getInstance().world, level);
    }
}
