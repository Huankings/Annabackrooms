package annina.world.levels.custom;

import annina.world.events.InteriorAmbience;
import annina.world.events.StationBlackout;
import annina.world.events.generic.lights.LightLevelFlicker;
import annina.world.generation.chunk_generator.InteriorChunkGenerator;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.BackroomsLevelWithLights;
import com.mojang.serialization.MapCodec;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * 支线室内层沿用原本的事件组件和过层生命周期。所有入口都落在首间房正中走道，
 * 本层没有根据玩家高度轮询的出口，必须主动使用带去向牌的门或电梯。
 */
public final class InteriorLevel extends BackroomsLevel implements BackroomsLevelWithLights {
    private LightState lightState = LightState.ON;

    public InteriorLevel(RegistryKey<World> world, MapCodec<InteriorChunkGenerator> codec) {
        super(world.getValue().getPath(), codec, new Vec3d(7.5, 20, 2.5), world);
        registerEvent("ambience", InteriorAmbience::new);
        if (codec == InteriorChunkGenerator.STATION) {
            registerEvent("blackout", StationBlackout::new);
            registerEvent("flicker", LightLevelFlicker::new);
        }
    }

    @Override public boolean rendersSky() { return false; }
    @Override public boolean rendersClouds() { return false; }
    @Override public boolean hasVanillaLighting() { return true; }
    @Override public int nextEventDelay() { return random.nextInt(540, 1200); }
    @Override public LightState getLightState() { return lightState; }

    @Override
    public void setLightState(LightState state) {
        if (state != lightState) {
            lightState = state;
            justChanged();
        }
    }

    @Override public void writeToNbt(NbtCompound tag) { tag.putString("lightState", lightState.name()); }
    @Override public void readFromNbt(NbtCompound tag) { lightState = LightState.read(tag.getString("lightState")); }
    @Override public void transitionOut(CrossDimensionTeleport teleport) {}

    @Override
    public void transitionIn(CrossDimensionTeleport teleport) {
        // 仅由成功传送路径调用，不在开始倒计时时提前宣布抵达。
        teleport.playerComponent().player.sendMessage(net.minecraft.text.Text.translatable(
                "spb-revamped.arrived." + getLevelId()), true);
    }
}
