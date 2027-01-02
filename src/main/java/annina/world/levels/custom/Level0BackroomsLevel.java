package annina.world.levels.custom;

import annina.SPBRevamped;
import annina.cca_stuff.PlayerComponent;
import annina.init.BackroomsLevels;
import annina.world.events.AbstractEvent;
import annina.world.events.generic.lights.LightLevelBlackout;
import annina.world.events.generic.lights.LightLevelFlicker;
import annina.world.events.level0.Level0IntercomBasic;
import annina.world.events.level0.Level0Music;
import annina.world.generation.chunk_generator.Level0ChunkGenerator;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.BackroomsLevelWithLights;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

public class Level0BackroomsLevel extends BackroomsLevel implements BackroomsLevelWithLights {

    private int blackoutCount = 0;
    private int intercomCount = 0;
    private LightState lightState = LightState.ON;

    public Level0BackroomsLevel() {
        super("level0", Level0ChunkGenerator.CODEC, new RoomCount(8), new Vec3d(1.5, 21, 1.5), BackroomsLevels.LEVEL0_WORLD_KEY);
    }

    @Override
    public boolean rendersClouds() {
        return false;
    }

    @Override
    public boolean rendersSky() {
        return false;
    }

    @Override
    public void register() {
        super.register();
        this.registerEvent("blackout", LightLevelBlackout::new);
        this.registerEvent("flicker", LightLevelFlicker::new);
        this.registerEvent("intercom", Level0IntercomBasic::new);
        this.registerEvent("music", Level0Music::new);

        this.registerTransition((world, trigger, level) -> {
            if (trigger.player.getY() > 11 || !trigger.player.isOnGround()) return List.of();
            return groupTransition(trigger, player -> getLevel1Transition(player, trigger));
        }, "level0->level1");
    }

    private LevelTransition getLevel1Transition(PlayerComponent component, PlayerComponent trigger) {
        BackroomsLevel target = BackroomsLevels.LEVEL1_BACKROOMS_LEVEL;
        Vec3d destination = target.getSpawnPos();
        // 同行者中只有同区块且已下到楼梯底部的玩家映射原坐标，其余人使用下一层的安全入口。
        if (component.player.getChunkPos().equals(trigger.player.getChunkPos()) && component.player.getY() <= 11) {
            var chunk = component.player.getChunkPos();
            destination = component.player.getPos().add(-chunk.getStartX(), 15, -chunk.getStartZ());
        }
        return new LevelTransition(30, (teleport, tick) -> {
            if (tick == 30 && component.player instanceof ServerPlayerEntity player) {
                SPBRevamped.sendLevelTransitionLightsOutPacket(player, 80);
            }
        }, new CrossDimensionTeleport(component, destination, this, target), (teleport, tick) -> {});
    }

    @Override
    public AbstractEvent getRandomEvent(World world) {
        AbstractEvent activeEvent = super.getRandomEvent(world);

        if (activeEvent instanceof LightLevelBlackout) {
            this.blackoutCount++;
            if (this.blackoutCount > 2) {
                while (activeEvent instanceof LightLevelBlackout) {
                    activeEvent = super.getRandomEvent(world);
                }
            }
        }

        return activeEvent;
    }

    @Override
    public int nextEventDelay() {
        return random.nextInt(1000, 1500);
    }

    @Override
    public void writeToNbt(NbtCompound nbt) {
        nbt.putInt("blackoutCount", blackoutCount);
        nbt.putInt("intercomCount", intercomCount);
        nbt.putString("lightState", lightState.name());
    }

    @Override
    public void readFromNbt(NbtCompound nbt) {
        this.blackoutCount = nbt.getInt("blackoutCount");
        this.intercomCount = nbt.getInt("intercomCount");
        this.lightState = LightState.read(nbt.getString("lightState"));
    }

    @Override
    public void transitionOut(CrossDimensionTeleport crossDimensionTeleport) {
    }

    @Override
    public void transitionIn(CrossDimensionTeleport crossDimensionTeleport) {

    }

    public int getIntercomCount() {
        return intercomCount;
    }

    public void setIntercomCount(int intercomCount) {
        this.justChanged();
        this.intercomCount = intercomCount;
    }

    public void addIntercomCount() {
        this.justChanged();
        this.intercomCount++;
    }

    public void setLightState(LightState lightState) {
        this.justChanged();
        this.lightState = lightState;
    }

    public LightState getLightState() {
        return this.lightState;
    }
}
