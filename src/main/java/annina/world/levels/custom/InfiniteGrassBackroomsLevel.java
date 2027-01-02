package annina.world.levels.custom;

import annina.cca_stuff.PlayerComponent;
import annina.init.BackroomsLevels;
import annina.world.events.infinite_grass.InfiniteGrassAmbience;
import annina.world.generation.chunk_generator.InfGrassChunkGenerator;
import annina.world.levels.BackroomsLevel;
import annina.init.ModGamerules;
import net.minecraft.world.TeleportTarget;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

public class InfiniteGrassBackroomsLevel extends BackroomsLevel {

    public InfiniteGrassBackroomsLevel() {
        super("inf_grass", InfGrassChunkGenerator.CODEC, new Vec3d(8.5, 31, 8.5), BackroomsLevels.INFINITE_FIELD_WORLD_KEY);
    }

    @Override
    public void register() {
        super.register();

        this.registerEvent("ambience", InfiniteGrassAmbience::new);

        this.registerTransition((world, playerComponent, from) -> {
            if (from instanceof InfiniteGrassBackroomsLevel && playerComponent.player.getPos().y > 57.5 && playerComponent.player.isOnGround()) {
                return groupTransition(playerComponent, this::getOverworldTransition);
            }

            return List.of();
        }, this.getLevelId() + "->" + BackroomsLevels.OVERWORLD_REPRESENTING_BACKROOMS_LEVEL.getLevelId());
    }

    private LevelTransition getOverworldTransition(PlayerComponent playerComponent) {
        ServerPlayerEntity player = (ServerPlayerEntity) playerComponent.player;
        boolean loop = player.getWorld().getGameRules().getBoolean(ModGamerules.STUCK_IN_BACKROOMS);
        BackroomsLevel destination = loop ? BackroomsLevels.LEVEL0_BACKROOMS_LEVEL : BackroomsLevels.OVERWORLD_REPRESENTING_BACKROOMS_LEVEL;
        Vec3d pos = destination.getSpawnPos();
        if (!loop) {
            ServerWorld overworld = player.getServerWorld().getServer().getOverworld();
            pos = player.getSpawnPointDimension() == World.OVERWORLD
                    ? player.getRespawnTarget(true, TeleportTarget.NO_OP).pos()
                    : player.getWorldSpawnPos(overworld, overworld.getSpawnPos()).toBottomCenterPos();
        }
        // 成功回到主世界后才恢复背包。永久后室规则开启时保留备份。
        return new LevelTransition(1, (teleport, tick) -> {},
                new CrossDimensionTeleport(playerComponent, pos, this, destination), (teleport, tick) -> {});
    }

    @Override
    public int nextEventDelay() {
        return random.nextInt(1000, 1200);
    }

    @Override
    public void writeToNbt(NbtCompound nbt) {

    }

    @Override
    public void readFromNbt(NbtCompound nbt) {

    }

    @Override
    public void transitionOut(CrossDimensionTeleport crossDimensionTeleport) {
    }

    @Override
    public void transitionIn(CrossDimensionTeleport crossDimensionTeleport) {
        crossDimensionTeleport.playerComponent().player.fallDistance = 0;
    }

    @Override
    public BoolTextPair allowsTorch() {
        return new BoolTextPair(false, Text.translatable("spb-revamped.flashlight.wet1").append(Text.translatable("spb-revamped.flashlight.wet2").formatted(Formatting.RED)));
    }

    @Override
    public boolean hasVanillaLighting() {
        return true;
    }
}
