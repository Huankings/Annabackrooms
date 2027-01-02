package annina.world.levels.custom;

import annina.SPBRevamped;
import annina.cca_stuff.PlayerComponent;
import annina.init.BackroomsLevels;
import annina.world.events.generic.lights.LightLevelFlicker;
import annina.world.events.level1.Level1Ambience;
import annina.world.events.level1.Level1Blackout;
import annina.world.generation.chunk_generator.Level1ChunkGenerator;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.BackroomsLevelWithLights;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.List;

public class Level1BackroomsLevel extends BackroomsLevel implements BackroomsLevelWithLights {
    private Level0BackroomsLevel.LightState lightState = BackroomsLevelWithLights.LightState.ON;

    public Level1BackroomsLevel() {
        super("level1", Level1ChunkGenerator.CODEC, new RoomCount(6, 24, 24, 12, 24), new Vec3d(6.5, 21, 3.5), BackroomsLevels.LEVEL1_WORLD_KEY);
    }

    @Override
    public void register() {
        super.register();

        this.registerEvent("blackout", Level1Blackout::new);
        this.registerEvent("flicker", LightLevelFlicker::new);
        this.registerEvent("ambience", Level1Ambience::new);

        this.registerTransition((world, trigger, level) -> {
            if (trigger.player.getY() > 12 || !trigger.player.isOnGround()) return List.of();
            return groupTransition(trigger, player -> getLevel2Transition(player, trigger));
        }, "level1->level2");
    }

    private LevelTransition getLevel2Transition(PlayerComponent component, PlayerComponent trigger) {
        BackroomsLevel target = BackroomsLevels.LEVEL2_BACKROOMS_LEVEL;
        Vec3d destination = target.getSpawnPos();
        // 同行者中只有同区块且已下到楼梯底部的玩家映射原坐标，其余人使用下一层的安全入口。
        if (component.player.getChunkPos().equals(trigger.player.getChunkPos()) && component.player.getY() <= 12) {
            var chunk = component.player.getChunkPos();
            destination = component.player.getPos().add(-chunk.getStartX() - 1, 8, -chunk.getStartZ());
        }
        return new LevelTransition(30, (teleport, tick) -> {
            if (tick == 30 && component.player instanceof ServerPlayerEntity player) {
                SPBRevamped.sendLevelTransitionLightsOutPacket(player, 80);
            }
        }, new CrossDimensionTeleport(component, destination, this, target), (teleport, tick) -> {});
    }

    @Override
    public int nextEventDelay() {
        return random.nextInt(1000, 1600);
    }

    @Override
    public void writeToNbt(NbtCompound nbt) {
        nbt.putString("lightState", lightState.name());
    }

    @Override
    public void readFromNbt(NbtCompound nbt) {
        this.lightState = BackroomsLevelWithLights.LightState.read(nbt.getString("lightState"));

    }

    @Override
    public void transitionOut(CrossDimensionTeleport crossDimensionTeleport) {

    }

    @Override
    public void transitionIn(CrossDimensionTeleport crossDimensionTeleport) {

    }

    public void setLightState(Level0BackroomsLevel.LightState lightState) {
        this.justChanged();
        this.lightState = lightState;
    }

    public Level0BackroomsLevel.LightState getLightState() {
        return this.lightState;
    }
}
