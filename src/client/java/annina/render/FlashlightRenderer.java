package annina.render;

import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.PlayerComponent;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.light.AreaLight;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;


public class FlashlightRenderer {
    private final MinecraftClient client;
    private final HashMap<AbstractClientPlayerEntity, ArrayList<AreaLight>> flashLightList2;

    public FlashlightRenderer(){
        this.client = MinecraftClient.getInstance();
        this.flashLightList2 = new HashMap<>();
    }

    public void renderFlashlightForEveryPlayer(float partialTicks) {
        if(client.world != null) {
            List<AbstractClientPlayerEntity> playerList = client.world.getPlayers();

            for (var player : java.util.List.copyOf(flashLightList2.keySet())) {
                if (!playerList.contains(player)) tryToRemoveFlashlight(player);
            }
            for (AbstractClientPlayerEntity player : playerList) {
                if (player != null) {
                    if(player.isSpectator() && !player.equals(client.player)){
                        tryToRemoveFlashlight(player);
                        continue;
                    }
                    PlayerComponent playerComponent = InitializeComponents.PLAYER.get(player);
                    // 同场队友也读取其本人同步的氙光增强状态。已有两束 Veil 灯也要即时更新距离。
                    boolean cave = client.world.getRegistryKey() == annina.init.BackroomsLevels.LEVEL8_WORLD_KEY;
                    float range = cave ? playerComponent.exploration.xenon() ? 19 : 10 : 25;
                    if (playerComponent.isFlashLightOn()
                            && client.world.getRegistryKey() != annina.init.BackroomsLevels.LEVEL6_WORLD_KEY) {
                        Vec3d playerPos = player.getCameraPosVec(partialTicks);
                        if (!flashLightList2.containsKey(player)) {
                            AreaLight areaLight = new AreaLight();
                            AreaLight areaLight2 = new AreaLight();
                            Quaternionf orientation = new Quaternionf().rotateXYZ((float) -Math.toRadians(player.getPitch(partialTicks)), (float) Math.toRadians(player.getYaw(partialTicks)), 0.0f);
                            VeilRenderSystem.renderer().getLightRenderer().addLight(areaLight
                                    .setBrightness(1f)
                                    .setDistance(range)
                                    .setSize(0, 0)
                                    .setPosition(playerPos.getX(), playerPos.getY(), playerPos.getZ())
                                    .setOrientation(orientation)
                            );
                            VeilRenderSystem.renderer().getLightRenderer().addLight(areaLight2
                                    .setBrightness(1f)
                                    .setAngle(0.25f)
                                    .setDistance(range)
                                    .setSize(0, 0)
                                    .setPosition(playerPos.getX(), playerPos.getY(), playerPos.getZ())
                                    .setOrientation(orientation)
                            );
                            ArrayList<AreaLight> list = new ArrayList<>();
                            list.add(areaLight);
                            list.add(areaLight2);
                            flashLightList2.put(player, list);
                        } else {
                            ArrayList<AreaLight> areaLightList = flashLightList2.get(player);

                            for(AreaLight areaLights : areaLightList) {
                                Quaternionf currentRot = new Quaternionf().rotateXYZ((float) -Math.toRadians(player.getPitch(partialTicks)), (float) Math.toRadians(player.getYaw(partialTicks)), 0.0f);
                                //*Fix for replay mod
                                float alpha = client.player.isSpectator() ? 1.0f : 0.7f * client.getRenderTickCounter().getLastFrameDuration();
                                areaLights.setDistance(range);
                                areaLights.setOrientation(areaLights.getOrientation().slerp(currentRot, Math.clamp(alpha, 0f, 1f)));
                                areaLights.setPosition(playerPos.getX(), playerPos.getY(), playerPos.getZ());
                            }
                        }
                    } else {
                        tryToRemoveFlashlight(player);
                    }
                }
            }
        }
    }

    public void tryToRemoveFlashlight(AbstractClientPlayerEntity player){
        if (flashLightList2.containsKey(player) && flashLightList2.get(player) != null) {
            ArrayList<AreaLight> areaLightList = flashLightList2.get(player);
            for(AreaLight areaLights : areaLightList){
                VeilRenderSystem.renderer().getLightRenderer().removeLight(areaLights);
            }
            flashLightList2.remove(player);
        }
    }

    public void clearFlashlights(){
        for (var player : java.util.List.copyOf(flashLightList2.keySet())) tryToRemoveFlashlight(player);
    }
}
