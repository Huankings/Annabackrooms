package annina.clientWrapper;

import annina.ModKeyBinds;
import annina.SPBRevampedClient;
import annina.block.custom.EmergencyLightBlock;
import annina.block.custom.FluorescentLightBlock;
import annina.block.custom.ThinFluorescentLightBlock;
import annina.block.custom.TinyFluorescentLightBlock;
import annina.block.entity.EmergencyLightBlockEntity;
import annina.block.entity.FluorescentLightBlockEntity;
import annina.block.entity.ThinFluorescentLightBlockEntity;
import annina.block.entity.TinyFluorescentLightBlockEntity;
import annina.cca_stuff.PlayerComponent;
import annina.compat.modmenu.ConfigStuff;
import annina.entity.client.SkinWalkerCapturedFlavorText;
import annina.entity.custom.SkinWalkerEntity;
import annina.entity.custom.SmilerEntity;
import annina.entity.ik.parts.sever_limbs.ServerLimb;
import annina.init.BackroomsLevels;
import annina.init.HelpfulHintManager;
import annina.init.ModSounds;
import annina.networking.InitializePackets;
import annina.sounds.*;
import annina.sounds.entity.SkinWalkerChaseSoundInstance;
import annina.sounds.entity.SmilerAmbienceSoundInstance;
import annina.sounds.entity.SmilerGlitchSoundInstance;
import annina.sounds.pipes.GasPipeSoundInstance;
import annina.sounds.pipes.WaterPipeSoundInstance;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.BackroomsLevelWithLights;
import annina.world.levels.custom.Level1BackroomsLevel;
import annina.world.levels.custom.Level2BackroomsLevel;
import annina.world.levels.custom.PoolroomsBackroomsLevel;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.light.AreaLight;
import foundry.veil.api.client.render.light.PointLight;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.RegistryKey;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.List;
import java.util.Optional;

import static annina.block.custom.ThinFluorescentLightBlock.FACE;
import static annina.block.custom.ThinFluorescentLightBlock.FACING;

/**
 * This class is just here to avoid dedicated server crashes.
 * Minecraft seams to crash even when a client class is present in a method without being called on the client.
 * This mostly happens with Sound Instances. And Veil lights.
 **/
public class ClientWrapper {
    private static net.minecraft.client.sound.SoundInstance GlitchAmbience, DeepAmbience, WaterPipeAmbience,
            GasPipeAmbience, WarpAmbience, PoolroomsNoonAmbience, PoolroomsSunsetAmbience, SmilerAmbience,
            WindAmbience, WindTunnelAmbience, interiorAmbience;
    private static final java.util.Map<SkinWalkerEntity, SkinWalkerChaseSoundInstance> chases = new java.util.IdentityHashMap<>();
    private static final java.util.Map<net.minecraft.block.entity.BlockEntity, Lights> lamps = new java.util.IdentityHashMap<>();
    private static final java.util.Random rng = new java.util.Random();

    // 灯具只在客户端持有 Veil 句柄，区块卸载时逐个释放，不清空其他模组的光源。
    private static class Lights {
        AreaLight areaLight1, areaLight2;
        PointLight pointLight;
        boolean initEmergencyLights, initNormalLights;
        EmergencyAlarmSoundInstance emergencyAlarmSoundInstance;

        void removeNormalLights() { if (initNormalLights) remove(); }
        void removeEmergencyLights() { if (initEmergencyLights) remove(); }
        void remove() {
            var renderer = VeilRenderSystem.renderer().getLightRenderer();
            if (pointLight != null) renderer.removeLight(pointLight);
            if (areaLight1 != null) renderer.removeLight(areaLight1);
            if (areaLight2 != null) renderer.removeLight(areaLight2);
            pointLight = null;
            areaLight1 = areaLight2 = null;
            initNormalLights = initEmergencyLights = false;
        }
    }

    private static Lights lightFor(net.minecraft.block.entity.BlockEntity lamp) {
        return lamps.computeIfAbsent(lamp, key -> new Lights());
    }

    private static void removeLamp(net.minecraft.block.entity.BlockEntity lamp) {
        var lights = lamps.remove(lamp);
        if (lights == null) return;
        lights.remove();
        if (lights.emergencyAlarmSoundInstance != null) {
            MinecraftClient.getInstance().getSoundManager().stop(lights.emergencyAlarmSoundInstance);
            ((EmergencyLightBlockEntity)lamp).setEmergencyAlarm(false);
        }
    }

    public static void clearLights() {
        for (var block : List.copyOf(lamps.keySet())) removeLamp(block);
        var manager = MinecraftClient.getInstance().getSoundManager();
        chases.values().forEach(manager::stop);
        chases.clear();
        for (var sound : new net.minecraft.client.sound.SoundInstance[]{GlitchAmbience, DeepAmbience, WaterPipeAmbience,
                interiorAmbience, GasPipeAmbience, WarpAmbience, PoolroomsNoonAmbience, PoolroomsSunsetAmbience, SmilerAmbience, WindAmbience, WindTunnelAmbience})
            if (sound != null) manager.stop(sound);
        GlitchAmbience = DeepAmbience = WaterPipeAmbience = GasPipeAmbience = WarpAmbience = PoolroomsNoonAmbience =
                PoolroomsSunsetAmbience = SmilerAmbience = WindAmbience = WindTunnelAmbience = interiorAmbience = null;
    }

    public static void init() {
        annina.block.entity.LightHooks.remove = ClientWrapper::removeLamp;
        annina.block.entity.LightHooks.tick = (world, pos, state, lamp) -> {
            switch (lamp) {
                case annina.block.entity.InteriorLampEntity block -> tickInteriorLight(world, pos, state, block);
                case EmergencyLightBlockEntity block -> tickEmergencyLight(world, pos, state, block);
                case FluorescentLightBlockEntity block -> doClientSideTick(world, pos, state, block);
                case ThinFluorescentLightBlockEntity block -> doClientSideThinFluorescentsTick(world, pos, state, rng, pos.toCenterPos(), block);
                case TinyFluorescentLightBlockEntity block -> doClientSideTinyFluorescentsTick(world, pos, state, rng, pos.toCenterPos(), block);
                case annina.block.entity.CeilingLightBlockEntity block -> {
                    var data = lightFor(block);
                    if (data.areaLight1 == null) {
                        Vec3d center = pos.toCenterPos().add(-0.5, -0.06, 0);
                        data.areaLight1 = new AreaLight();
                        VeilRenderSystem.renderer().getLightRenderer().addLight(data.areaLight1
                            .setBrightness(2.58f).setSize(0.9, 0).setAngle((float)Math.toRadians(60.4))
                            .setOrientation(new Quaternionf().rotateX((float)-Math.PI / 2))
                            .setPosition(new Vector3d(center.x, center.y, center.z)).setDistance(15));
                    }
                }
                default -> {}
            }
        };
    }

    private static void tickInteriorLight(World world, BlockPos pos, BlockState state,
                                          annina.block.entity.InteriorLampEntity lamp) {
        var client = MinecraftClient.getInstance();
        // 同一盏灯只持有一个 Veil 句柄。远处、断电、换层及关闭滤镜时立即释放，保留原版光照作后备。
        if (client.player == null || client.world != world || !SPBRevampedClient.shouldRenderCameraEffect()
                || !state.get(annina.block.custom.InteriorLampBlock.LIT)
                || !pos.isWithinDistance(client.player.getPos(), Math.min(30, ConfigStuff.getLightRenderDistance()))) {
            removeLamp(lamp);
            return;
        }
        var data = lightFor(lamp);
        if (data.pointLight != null) return;
        if (world.getRegistryKey() == BackroomsLevels.LEVEL8_WORLD_KEY) {
            // 只给间隔摆放的晶簇和营地灯分配点光源。菌盖、石手和滴石仍由区块网格批量绘制。
            var id = net.minecraft.registry.Registries.BLOCK.getId(state.getBlock()).getPath();
            int rgb = switch (id) {
                case "grotto_blue" -> 0x36deff;
                case "grotto_red" -> 0xff304a;
                case "grotto_lilac" -> 0xd979ff;
                case "grotto_jade" -> 0x9aff71;
                case "grotto_ice" -> 0x81beff;
                case "grotto_orange" -> 0xff932a;
                default -> 0xffc475;
            };
            boolean camp = id.endsWith("amber") || id.endsWith("orange");
            var center = pos.toCenterPos();
            data.pointLight = new PointLight();
            VeilRenderSystem.renderer().getLightRenderer().addLight(data.pointLight
                    .setPosition(center.x, center.y + (camp ? .19 : .45), center.z)
                    .setRadius(camp ? 9 : 7.8f)
                    .setColor((rgb >> 16) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f)
                    .setBrightness(camp ? 1.62f : 2.28f));
            return;
        }
        boolean office = world.getRegistryKey() == BackroomsLevels.LEVEL4_WORLD_KEY;
        boolean hotel = world.getRegistryKey() == BackroomsLevels.LEVEL5_WORLD_KEY;
        boolean wall = state.isOf(annina.init.InteriorBlocks.fixture("wall_sconce"));
        boolean steam = state.isOf(annina.init.InteriorBlocks.fixture("steam_lamp"));
        Vec3d center = pos.toCenterPos();
        if (wall) center = center.add(Vec3d.of(state.get(annina.block.custom.FixtureBlock.FACING).getVector()).multiply(.25));
        data.pointLight = new PointLight();
        VeilRenderSystem.renderer().getLightRenderer().addLight(data.pointLight
                .setPosition(center.x, center.y - (wall ? 0 : .28), center.z)
                .setRadius(wall ? 4.3f : office ? 7.3f : 6.6f)
                .setColor(office ? .87f : 1f, hotel ? (steam ? .51f : .72f) : .96f, hotel ? (steam ? .29f : .4f) : office ? 1f : .79f)
                .setBrightness(office ? .58f : wall ? .52f : 1f));
    }

    public static void skinWalkerPlayStepSound(ServerLimb limb) {
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
            MinecraftClient client = MinecraftClient.getInstance();
            client.getSoundManager().play(new PositionedSoundInstance(ModSounds.SKINWALKER_FOOTSTEP, SoundCategory.HOSTILE, 10.0f, 1.0f, limb.random, limb.pos.x, limb.pos.y, limb.pos.z));
        }
    }

    public static void walkerPlayStepSound(ServerLimb limb) {
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
            MinecraftClient client = MinecraftClient.getInstance();
            client.getSoundManager().play(new PositionedSoundInstance(ModSounds.WALKER_FOOTSTEP, SoundCategory.HOSTILE, 10.0f, 1.0f, limb.random, limb.pos.x, limb.pos.y, limb.pos.z));
        }
    }

    public static void tickClientPlayerComponent(PlayerComponent playerComponent) {
        MinecraftClient client = MinecraftClient.getInstance();

        if (client.player != null && playerComponent.player == client.player) {
            SoundManager soundManager = client.getSoundManager();

            ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
            ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

            //Get a list of all the smilers in the area and see if any of them can see you
            List<SmilerEntity> smilerEntityList = playerComponent.player.getWorld().getEntitiesByClass(SmilerEntity.class, playerComponent.player.getBoundingBox().expand(15, 1, 15), livingEntity -> true);
            boolean isSeen = false;
            if (!smilerEntityList.isEmpty()) {
                for (SmilerEntity smiler : smilerEntityList) {
                    if (smiler.canSee(playerComponent.player)) {
                        playerComponent.setShouldGlitch(true);
                        isSeen = true;
                        break;
                    }
                }

            }

            if (!isSeen) {
                playerComponent.setShouldGlitch(false);
            }

            //Update smiler glitch effect
            if (playerComponent.shouldGlitch()) {
                playerComponent.glitchTick = Math.min(playerComponent.glitchTick + 1, 80);
                playerComponent.glitchTimer = Math.min((float) playerComponent.glitchTick / 80, 1.0f);

                if (!soundManager.isPlaying(GlitchAmbience)) {
                    GlitchAmbience = new SmilerGlitchSoundInstance(playerComponent.player);
                    soundManager.play(GlitchAmbience);
                }



            } else if (!playerComponent.isTeleportingToPoolrooms() && (!(SPBRevampedClient.isInLevel(BackroomsLevels.LEVEL324_BACKROOMS_LEVEL) && playerComponent.player.getWorld().getBlockState(playerComponent.player.getBlockPos().offset(Direction.DOWN, 2)).isOf(Blocks.GREEN_WOOL)))) {
                playerComponent.glitchTick = Math.max(playerComponent.glitchTick - 1, 0);
                playerComponent.glitchTimer = Math.max((float) playerComponent.glitchTick / 80, 0.0f);

                if (playerComponent.glitchTimer <= 0) {
                    if (soundManager.isPlaying(GlitchAmbience)) {
                        soundManager.stop(GlitchAmbience);
                    }
                }


            }

            if (SPBRevampedClient.isInLevel(BackroomsLevels.LEVEL324_BACKROOMS_LEVEL) && playerComponent.player.getWorld().getBlockState(playerComponent.player.getBlockPos().offset(Direction.DOWN, 2)).isOf(Blocks.GREEN_WOOL)) {
                playerComponent.glitchTick = Math.min(playerComponent.glitchTick + 4, 120);
                playerComponent.glitchTimer = (float) playerComponent.glitchTick / 30;

                if (!soundManager.isPlaying(GlitchAmbience)) {
                    GlitchAmbience = new SmilerGlitchSoundInstance(playerComponent.player);
                    soundManager.play(GlitchAmbience);
                }



            }


            //Teleporting to poolrooms Glitch
            if (playerComponent.isTeleportingToPoolrooms()) {
                playerComponent.glitchTick = Math.min(playerComponent.glitchTick + 1, 120);
                playerComponent.glitchTimer = Math.min((float) playerComponent.glitchTick / 120, 1.0f);

                if (!soundManager.isPlaying(GlitchAmbience)) {
                    GlitchAmbience = new SmilerGlitchSoundInstance(playerComponent.player);
                    soundManager.play(GlitchAmbience);
                }
            }

            ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
            ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

            //Sync Target Entity for updating SkinWalker suspicion
            if (playerComponent.getTargetEntity() != client.targetedEntity) {
                playerComponent.setTargetEntity(client.targetedEntity);

                ClientPlayNetworking.send(new InitializePackets.Target(client.targetedEntity == null ? -1 : client.targetedEntity.getId()));
            }

            ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
            ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

            //Flavor text while being controlled by the SkinWalker
            if (playerComponent.hasBeenCaptured() && !playerComponent.isBeingCaptured()) {
                SkinWalkerCapturedFlavorText.tickFlavorText(playerComponent.player);
            }

            ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
            ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

            //Client side stuff for level 0 -> 1 and 1 -> 2 and so on.

            Optional<BackroomsLevel> backroomsLevel = BackroomsLevels.getLevel(playerComponent.player.getWorld());

            if (backroomsLevel.isPresent()) {
                BackroomsLevel level = backroomsLevel.get();

                // 传送由服务器按同层玩家统一排程，客户端只管理手电和过场。

                if (ModKeyBinds.toggleFlashlight.wasPressed() && !SPBRevampedClient.getCutsceneManager().isPlaying && !SPBRevampedClient.getCutsceneManager().blackScreen.isBlackScreen && !playerComponent.hasBeenCaptured() && !playerComponent.isBeingCaptured()) {
                    playerComponent.player.playSound(ModSounds.FLASHLIGHT_CLICK, 0.5f, 1);
                    if (!playerComponent.exploration.canSwitchOn()) {
                        playerComponent.player.sendMessage(net.minecraft.text.Text.translatable("spb-revamped.deep.discharged"), true);
                    } else if (level.allowsTorch().value()) {
                        playerComponent.setFlashLightOn(!playerComponent.isFlashLightOn());
                        HelpfulHintManager.disableFlashlightHint();

                        if (!playerComponent.player.isSpectator()) {
                            SPBRevampedClient.sendComponentSyncPacket(playerComponent.isFlashLightOn(), "flashlight");
                        }
                    } else {
                        playerComponent.setFlashLightOn(false);
                        playerComponent.player.sendMessage(level.allowsTorch().string(), true);
                    }
                } else if (playerComponent.hasBeenCaptured() && playerComponent.isBeingCaptured()) {
                    if (playerComponent.isFlashLightOn()) {
                        playerComponent.setFlashLightOn(false);

                        SPBRevampedClient.sendComponentSyncPacket(playerComponent.isFlashLightOn(), "flashlight");
                    }
                }

                if (!level.allowsTorch().value()) {
                    if (playerComponent.isFlashLightOn()) {
                        SPBRevampedClient.sendComponentSyncPacket(false, "flashlight");
                    }
                    playerComponent.setFlashLightOn(false);
                }

                ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
                ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
            }


            ////AMBIENCE////
            RegistryKey<World> levelKey = playerComponent.player.getWorld().getRegistryKey();

            // 从资源重载恢复后才补开声音。静音或设备不可用时至多每秒尝试一次。
            if ((levelKey == BackroomsLevels.LEVEL3_WORLD_KEY || levelKey == BackroomsLevels.LEVEL4_WORLD_KEY
                    || levelKey == BackroomsLevels.LEVEL5_WORLD_KEY) && client.player.age % 20 == 0
                    && client.player.isAlive() && !soundManager.isPlaying(interiorAmbience)) {
                interiorAmbience = new annina.sounds.InteriorLoopSound(client.player);
                soundManager.play(interiorAmbience);
            }
            if ((levelKey == BackroomsLevels.LEVEL1_WORLD_KEY || levelKey == BackroomsLevels.LEVEL2_WORLD_KEY) && !soundManager.isPlaying(DeepAmbience)) {
                DeepAmbience = new AmbientSoundInstance(playerComponent.player);
                soundManager.play(DeepAmbience);
            }

            if (levelKey == BackroomsLevels.LEVEL2_WORLD_KEY && !soundManager.isPlaying(WaterPipeAmbience) && !soundManager.isPlaying(GasPipeAmbience)) {
                WaterPipeAmbience = new WaterPipeSoundInstance(playerComponent.player);
                GasPipeAmbience = new GasPipeSoundInstance(playerComponent.player);

                soundManager.play(WaterPipeAmbience);
                soundManager.play(GasPipeAmbience);
            }

            if ((BackroomsLevels.getLevel(playerComponent.player.getWorld()).orElse(BackroomsLevels.OVERWORLD_REPRESENTING_BACKROOMS_LEVEL))
                    instanceof Level2BackroomsLevel level) {
                if (levelKey == BackroomsLevels.LEVEL2_WORLD_KEY && !soundManager.isPlaying(WarpAmbience) && level.isWarping()) {
                    WarpAmbience = new CreakingSoundInstance(playerComponent.player);
                    soundManager.play(WarpAmbience);
                }
            }

            if ((BackroomsLevels.getLevel(playerComponent.player.getWorld()).orElse(BackroomsLevels.OVERWORLD_REPRESENTING_BACKROOMS_LEVEL))
                    instanceof PoolroomsBackroomsLevel level) {
                if (level.isNoon() && !soundManager.isPlaying(PoolroomsNoonAmbience)) {
                    PoolroomsNoonAmbience = new PoolroomsNoonAmbienceSoundInstance(playerComponent.player);
                    soundManager.play(PoolroomsNoonAmbience);
                }
            }

            if ((BackroomsLevels.getLevel(playerComponent.player.getWorld()).orElse(BackroomsLevels.OVERWORLD_REPRESENTING_BACKROOMS_LEVEL))
                    instanceof PoolroomsBackroomsLevel level) {
                if (!level.isNoon() && !soundManager.isPlaying(PoolroomsSunsetAmbience)) {
                    PoolroomsSunsetAmbience = new PoolroomsSunsetAmbienceSoundInstance(playerComponent.player);
                    soundManager.play(PoolroomsSunsetAmbience);
                }
            }

            if ((BackroomsLevels.getLevel(playerComponent.player.getWorld()).orElse(BackroomsLevels.OVERWORLD_REPRESENTING_BACKROOMS_LEVEL))
                    instanceof Level1BackroomsLevel level) {
                if (level.getLightState() == BackroomsLevelWithLights.LightState.BLACKOUT && !soundManager.isPlaying(SmilerAmbience)) {
                    SmilerAmbience = new SmilerAmbienceSoundInstance(playerComponent.player);
                    soundManager.play(SmilerAmbience);
                }
            }

            if ((levelKey == BackroomsLevels.INFINITE_FIELD_WORLD_KEY) && !soundManager.isPlaying(WindAmbience)) {
                WindAmbience = new InfiniteGrassAmbienceSoundInstance(playerComponent.player);
                soundManager.play(WindAmbience);
            }

            if ((levelKey == BackroomsLevels.LEVEL324_WORLD_KEY) && !soundManager.isPlaying(WindAmbience) && playerComponent.player.getY() > 20) {
                WindAmbience = new InfiniteGrassAmbienceSoundInstance(playerComponent.player);
                if (soundManager.isPlaying(WindTunnelAmbience)) {
                    soundManager.stop(WindTunnelAmbience);
                }
                soundManager.play(WindAmbience);
            }

            if ((levelKey == BackroomsLevels.LEVEL324_WORLD_KEY) && !soundManager.isPlaying(WindTunnelAmbience) && playerComponent.player.getY() < 20) {
                WindTunnelAmbience = new WindTunnelAmbienceSoundInstance(playerComponent.player);
                if (soundManager.isPlaying(WindAmbience)) {
                    soundManager.stop(WindAmbience);
                }
                soundManager.play(WindTunnelAmbience);
            }

            ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
            ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

            //Level0 Cutscene
            if (playerComponent.player.isInsideWall() && playerComponent.player.getWorld().getRegistryKey() == World.OVERWORLD && !playerComponent.isDoingCutscene()) {
                playerComponent.suffocationTimer++;
                if (playerComponent.suffocationTimer >= 40) {
                    playerComponent.setDoingCutscene(true);
                    playerComponent.suffocationTimer = 0;
                }
            }

        }
    }

    public static void onRemoveSkinWalkerClientSide(SkinWalkerEntity entity) {
        var sound = chases.remove(entity);
        if (sound != null) MinecraftClient.getInstance().getSoundManager().stop(sound);
    }

    public static void handleSkinWalkerEntityClientSide(SkinWalkerEntity entity) {
        var manager = MinecraftClient.getInstance().getSoundManager();
        var sound = chases.computeIfAbsent(entity, SkinWalkerChaseSoundInstance::new);
        if (!manager.isPlaying(sound)) manager.play(sound);
    }

    public static void tickEmergencyLight(World world, BlockPos pos, BlockState state, EmergencyLightBlockEntity block) {
        var light = lightFor(block);
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;

        if (player == null) {
            return;
        }

        if (state.get(EmergencyLightBlock.RED_LIGHT)) {
            if (!block.playingEmergencyAlarm) {
                light.emergencyAlarmSoundInstance = new EmergencyAlarmSoundInstance(block, player);
                client.getSoundManager().play(light.emergencyAlarmSoundInstance);
                block.setEmergencyAlarm(true);
            }

            AxisAngle4f axisAngle4d = new AxisAngle4f();
            Quaternionf quaternionf = new Quaternionf();
            Vec3d centerPos = pos.toCenterPos();
            switch (state.get(EmergencyLightBlock.FACE)) {
                case WALL -> {
                    switch (state.get(EmergencyLightBlock.FACING)) {
                        case EAST -> {
                            axisAngle4d.set(0.0f, 1, 0, 0);
                            quaternionf.rotateXYZ(0.0f, 0.0f, (float) Math.toRadians(90.0f));
                            centerPos = centerPos.add(-0.28125, 0.0f, 0.0f);
                        }
                        case WEST -> {
                            axisAngle4d.set(0.0f, -1, 0, 0);
                            quaternionf.rotateXYZ(0.0f, 0.0f, (float) Math.toRadians(90.0f));
                            centerPos = centerPos.add(0.28125, 0.0f, 0.0f);
                        }
                        case NORTH -> {
                            axisAngle4d.set(0.0f, 0, 0, -1);
                            quaternionf.rotateXYZ((float) Math.toRadians(90.0f), 0.0f, 0.0f);
                            centerPos = centerPos.add(0.0f, 0.0f, 0.28125);
                        }
                        case SOUTH -> {
                            axisAngle4d.set(0.0f, 0, 0, 1);
                            quaternionf.rotateXYZ((float) Math.toRadians(90.0f), 0.0f, 0.0f);
                            centerPos = centerPos.add(0.0f, 0.0f, -0.28125);
                        }
                    }

                }
                case FLOOR -> {
                    axisAngle4d.set(0.0f, 0, 1, 0);
                    centerPos = centerPos.add(0.0f, -0.28125, 0.0f);
                }
                default -> {
                    axisAngle4d.set(0.0f, 0, -1, 0);
                    centerPos = centerPos.add(0.0f, 0.28125, 0.0f);
                }
            }

            light.removeNormalLights();

            if (!light.initEmergencyLights) {
                light.areaLight1 = new AreaLight();
                light.areaLight2 = new AreaLight();
                light.pointLight = new PointLight();


                VeilRenderSystem.renderer().getLightRenderer().addLight(light.areaLight1
                        .setBrightness(1.0f)
                        .setColor(1.0f, 0.0f, 0.0f)
                        .setSize(0.0, 0.0)
                        .setAngle((float) Math.toRadians(50.0f))
                        .setOrientation(new Quaternionf().rotateXYZ(0, 0, 0))
                        .setPosition(new Vector3d(centerPos.x, centerPos.y, centerPos.z))
                        .setDistance(15)
                );
                VeilRenderSystem.renderer().getLightRenderer().addLight(light.areaLight2
                        .setBrightness(1.0f)
                        .setColor(1.0f, 0.0f, 0.0f)
                        .setSize(0.0, 0.0)
                        .setAngle((float) Math.toRadians(50.0f))
                        .setOrientation(new Quaternionf().rotateXYZ(0, 0, 0))
                        .setPosition(new Vector3d(centerPos.x, centerPos.y, centerPos.z))
                        .setDistance(15)
                );
                VeilRenderSystem.renderer().getLightRenderer().addLight(light.pointLight
                        .setBrightness(0.5f)
                        .setColor(1.0f, 0.0f, 0.0f)
                        .setPosition(new Vector3d(centerPos.x, centerPos.y, centerPos.z))
                        .setRadius(15.0f)
                );
                light.initEmergencyLights = true;
            }

            Quaternionf quaternionf1 = new Quaternionf(quaternionf);
            light.areaLight1.setOrientation(quaternionf1.rotateLocalY((float) Math.toRadians(block.randomOffset + world.getTime() * 20)));

            Quaternionf quaternionf2 = new Quaternionf(quaternionf);
            light.areaLight2.setOrientation(quaternionf2.rotateLocalY((float) Math.toRadians(block.randomOffset + 180.0f + world.getTime() * 20)));

            return;
        }

        if (block.playingEmergencyAlarm) {
            client.getSoundManager().stop(light.emergencyAlarmSoundInstance);
            light.emergencyAlarmSoundInstance = null;
            block.setEmergencyAlarm(false);
        }

        light.removeEmergencyLights();

        if (!light.initNormalLights) {
            light.pointLight = new PointLight();
            Vec3d centerPos = pos.toCenterPos().add(0.0f, -0.15625f, 0.0f);
            VeilRenderSystem.renderer().getLightRenderer().addLight(light.pointLight
                    .setBrightness(1.0f)
                    .setPosition(new Vector3d(centerPos.x, centerPos.y, centerPos.z))
                    .setRadius(15.0f)
            );
            light.initNormalLights = true;
        }
    }

    public static void doClientSideThinFluorescentsTick(World world, BlockPos pos, BlockState state, java.util.Random random1, Vec3d position, ThinFluorescentLightBlockEntity block) {
        var light = lightFor(block);
        ClientPlayerEntity player = MinecraftClient.getInstance().player;

        if (player != null) {
            Vec3d playerPos = player.getPos();
            double distance;

            if (world.getRegistryKey() == BackroomsLevels.LEVEL2_WORLD_KEY) {
                distance = Math.min(ConfigStuff.getLightRenderDistance(), 32);
            } else {
                distance = ConfigStuff.getLightRenderDistance();
            }

            boolean withinDistance = pos.isWithinDistance(playerPos, distance);

            if (withinDistance) {
                if (!state.get(ThinFluorescentLightBlock.COPY) && pos.isWithinDistance(playerPos, 15.0f)) {
                    if (block.prevOn != world.getBlockState(pos).get(ThinFluorescentLightBlock.ON)) {
                        MinecraftClient.getInstance().getSoundManager().play(new PositionedSoundInstance(ModSounds.LIGHT_BLINK, SoundCategory.AMBIENT, 0.2F, random1.nextFloat(0.9f, 1.1f), block.random, pos));
                    }
                }

                if (!state.get(ThinFluorescentLightBlock.COPY) && state.get(ThinFluorescentLightBlock.ON) && !state.get(ThinFluorescentLightBlock.BLACKOUT)) {

                    if (!block.isPlayingSound() && pos.isWithinDistance(playerPos, 15.0f) && !SPBRevampedClient.blackScreen) {
                        MinecraftClient.getInstance().getSoundManager().play(new ThinFluorescentLightSoundInstance(block, player));
                        block.setPlayingSound(true);
                    }

                    if (light.pointLight == null) {
                        light.pointLight = new PointLight();
                        VeilRenderSystem.renderer().getLightRenderer().addLight(light.pointLight
                                .setRadius(18f)
                                .setBrightness(0.0024f)
                        );
                        switch (state.get(FACE)) {
                            case FLOOR:
                                light.pointLight.setPosition(position.x, position.y, position.z);
                            case WALL:
                                switch (state.get(FACING)) {
                                    case EAST:
                                        light.pointLight.setPosition(position.x, position.y, position.z + 0.5);
                                    case WEST:
                                        light.pointLight.setPosition(position.x, position.y, position.z - 0.5);
                                    case SOUTH:
                                        light.pointLight.setPosition(position.x + 0.5, position.y, position.z);
                                    case NORTH:
                                    default:
                                        light.pointLight.setPosition(position.x - 0.5, position.y, position.z);
                                }
                            case CEILING:
                            default:
                                light.pointLight.setPosition(position.x, position.y, position.z);

                        }

                        switch (world.getRegistryKey().getValue().toString()) {
                            case "spb-revamped:poolrooms": {
                                light.pointLight
                                        .setColor(175, 175, 255)
                                        .setBrightness(0.0035f);
                            }
                            break;
                            case "spb-revamped:level0": {
                                light.pointLight
                                        .setColor(200, 200, 255)
                                        .setBrightness(0.005f);
                            }
                            break;
                            default: {
                                light.pointLight.setColor(255, 255, 255);
                            }
                        }

                        if (world.getRegistryKey() == BackroomsLevels.LEVEL2_WORLD_KEY) {
                            light.pointLight
                                    .setColor(200, 200, 255)
                                    .setBrightness(0.005f);
                        }
                    }
                } else {
                    if (light.pointLight != null) {
                        VeilRenderSystem.renderer().getLightRenderer().removeLight(light.pointLight);
                        light.pointLight = null;
                    }
                }
            } else {
                if (light.pointLight != null) {
                    VeilRenderSystem.renderer().getLightRenderer().removeLight(light.pointLight);
                    light.pointLight = null;
                }
            }
        }
    }


    public static void doClientSideTinyFluorescentsTick(World world, BlockPos pos, BlockState state, java.util.Random random1, Vec3d position, TinyFluorescentLightBlockEntity block) {
        var light = lightFor(block);
        ClientPlayerEntity player = MinecraftClient.getInstance().player;

        if (player != null) {
            Vec3d playerPos = player.getPos();
            double distance;

            if (world.getRegistryKey() == BackroomsLevels.LEVEL2_WORLD_KEY) {
                distance = Math.min(ConfigStuff.getLightRenderDistance(), 32);
            } else {
                distance = ConfigStuff.getLightRenderDistance();
            }

            boolean withinDistance = pos.isWithinDistance(playerPos, distance);

            if (withinDistance) {
                if (!state.get(TinyFluorescentLightBlock.COPY) && pos.isWithinDistance(playerPos, 15.0f)) {
                    if (block.prevOn != world.getBlockState(pos).get(TinyFluorescentLightBlock.ON)) {
                        MinecraftClient.getInstance().getSoundManager().play(new PositionedSoundInstance(ModSounds.LIGHT_BLINK, SoundCategory.AMBIENT, 0.2F, random1.nextFloat(0.9f, 1.1f), block.random, pos));
                    }
                }

                if (!state.get(TinyFluorescentLightBlock.COPY) && state.get(TinyFluorescentLightBlock.ON) && !state.get(TinyFluorescentLightBlock.BLACKOUT)) {

                    if (!block.isPlayingSound() && pos.isWithinDistance(playerPos, 15.0f) && !SPBRevampedClient.blackScreen) {
                        MinecraftClient.getInstance().getSoundManager().play(new TinyFluorescentLightSoundInstance(block, player));
                        block.setPlayingSound(true);
                    }

                    if (light.pointLight == null) {
                        light.pointLight = new PointLight();
                        VeilRenderSystem.renderer().getLightRenderer().addLight(light.pointLight
                                .setRadius(18f)
                                .setBrightness(0.0024f)
                        );

                        light.pointLight.setPosition(position.x, position.y, position.z);

                        light.pointLight.setColor(255, 255, 255);

                        if (world.getRegistryKey().equals(BackroomsLevels.POOLROOMS_WORLD_KEY)) {
                            light.pointLight
                                    .setColor(175, 175, 255)
                                    .setBrightness(0.0035f);
                        }

                        if (world.getRegistryKey() == BackroomsLevels.LEVEL2_WORLD_KEY) {
                            light.pointLight
                                    .setColor(200, 200, 255)
                                    .setBrightness(0.005f);
                        }

                        if (world.getRegistryKey().equals(BackroomsLevels.LEVEL0_WORLD_KEY)) {
                            light.pointLight
                                    .setColor(200, 200, 255)
                                    .setBrightness(0.005f);
                        }
                    }
                } else {
                    if (light.pointLight != null) {
                        VeilRenderSystem.renderer().getLightRenderer().removeLight(light.pointLight);
                        light.pointLight = null;
                    }
                }
            } else {
                if (light.pointLight != null) {
                    VeilRenderSystem.renderer().getLightRenderer().removeLight(light.pointLight);
                    light.pointLight = null;
                }
            }
        }
    }

    public static void doClientSideTick(World world, BlockPos pos, BlockState state, FluorescentLightBlockEntity block) {
        var light = lightFor(block);
        if (!world.isClient) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;

        Vec3d position = pos.toCenterPos();

        if (player != null) {

            if (!state.get(FluorescentLightBlock.COPY)) {
                if (pos.isWithinDistance(player.getPos(), 20)) {
                    if (block.prevOn != world.getBlockState(pos).get(FluorescentLightBlock.ON)) {
                        client.getSoundManager().play(new PositionedSoundInstance(ModSounds.LIGHT_BLINK, SoundCategory.AMBIENT, 0.1F, block.random1.nextFloat(0.9f, 1.1f), block.random, pos));
                    }
                }
            }

            Vec3d playerPos = player.getPos();
            boolean withinDistance = pos.isWithinDistance(playerPos, ConfigStuff.getLightRenderDistance());
            if (withinDistance) {
                if (!state.get(FluorescentLightBlock.COPY) &&
                        state.get(FluorescentLightBlock.ON) &&
                        !state.get(FluorescentLightBlock.BLACKOUT)) {
                    if (!block.isPlayingSound() && pos.isWithinDistance(playerPos, 16.0f) && !state.get(FluorescentLightBlock.BLACKOUT) && !SPBRevampedClient.blackScreen) {
                        MinecraftClient.getInstance().getSoundManager().play(new FluorescentLightSoundInstance(block, player));
                        block.setPlayingSound(true);
                    }

                    if (light.pointLight == null) {
                        light.pointLight = new PointLight();
                        VeilRenderSystem.renderer().getLightRenderer().addLight(light.pointLight
                                .setRadius(13f)
                                .setColor((float) 255 / 255, (float) 240 / 255, (float) 100 / 255)
                                .setPosition(position.x, position.y - 1, position.z)
                                .setBrightness(1.0f)
                        );
                    }
                } else {
                    if (light.pointLight != null) {
                        VeilRenderSystem.renderer().getLightRenderer().removeLight(light.pointLight);
                        light.pointLight = null;
                    }
                    block.setPlayingSound(false);
                }

            } else {
                if (light.pointLight != null) {
                    VeilRenderSystem.renderer().getLightRenderer().removeLight(light.pointLight);
                    light.pointLight = null;
                }
            }
        }
    }

}
