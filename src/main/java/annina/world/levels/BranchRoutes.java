package annina.world.levels;

import annina.SPBRevamped;
import annina.cca_stuff.InitializeComponents;
import annina.init.InteriorBlocks.Kind;
import annina.world.levels.custom.InteriorLevel;
import annina.world.levels.custom.DeepLevel;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import static annina.init.BackroomsLevels.*;

/** 方案 A 的有向连接。调试命令不经过这里；第 2 层原有的半径出口依然由原来的轮询规则负责。 */
public final class BranchRoutes {
    private static final int DURATION = 22;

    private BranchRoutes() {}

    public static @Nullable BackroomsLevel destination(RegistryKey<World> source, Kind kind) {
        return switch (kind) {
            case TO_PIPES -> source == LEVEL4_WORLD_KEY || source == LEVEL8_WORLD_KEY ? LEVEL2_BACKROOMS_LEVEL : null;
            case TO_STATION -> source == LEVEL2_WORLD_KEY || source == LEVEL4_WORLD_KEY || source == LEVEL5_WORLD_KEY
                    ? LEVEL3_BACKROOMS_LEVEL : null;
            case TO_OFFICE -> source == LEVEL2_WORLD_KEY || source == LEVEL3_WORLD_KEY || source == LEVEL5_WORLD_KEY
                    ? LEVEL4_BACKROOMS_LEVEL : null;
            case TO_HOTEL -> source == LEVEL3_WORLD_KEY || source == LEVEL4_WORLD_KEY || source == LEVEL6_WORLD_KEY
                    ? LEVEL5_BACKROOMS_LEVEL : null;
            // 只承认这七条新增有向边。普通楼梯、旧管环和风道装饰没有出口行为。
            case TO_DARK -> source == LEVEL4_WORLD_KEY || source == LEVEL5_WORLD_KEY || source == LEVEL7_WORLD_KEY
                    ? LEVEL6_BACKROOMS_LEVEL : null;
            case TO_SEA -> source == LEVEL6_WORLD_KEY ? LEVEL7_BACKROOMS_LEVEL : null;
            case TO_CAVE -> source == LEVEL7_WORLD_KEY ? LEVEL8_BACKROOMS_LEVEL : null;
            default -> null;
        };
    }

    public static float entryYaw(ServerWorld world) {
        return world.getRegistryKey() == LEVEL7_WORLD_KEY ? 180 : 0;
    }

    public static Vec3d returnPoint(int radius) {
        // 从办公室或菌林返回时落在正向检修门之后，和池室触发线留足停止距离。异常小的专服配置退回原入口。
        if (radius < 40) return LEVEL2_BACKROOMS_LEVEL.getSpawnPos();
        return new Vec3d(.5, 20, Math.min(radius - 12, radius - radius / 4 + 6) + .5);
    }

    public static void use(ServerPlayerEntity trigger, Kind kind, BlockPos pos) {
        ServerWorld world = trigger.getServerWorld();
        var from = getLevel(world).orElse(null);
        var to = destination(world.getRegistryKey(), kind);
        var state = InitializeComponents.PLAYER.get(trigger);
        if (from == null || to == null || world.getServer().getWorld(to.getWorldKey()) == null) {
            trigger.sendMessage(Text.translatable("spb-revamped.door.unavailable"), true);
            return;
        }
        if (!trigger.isAlive() || trigger.isSpectator() || state.hasBeenCaptured()
                || state.currentTransition != null || !trigger.canInteractWithBlockAt(pos, 1.0)) return;

        // 只检查本次同行范围内的冲突。分散探索的两队可同时使用不同出口，近处已开始的过场仍优先。
        if (world.getPlayers().stream().anyMatch(p -> p.isAlive()
                && BackroomsLevel.withinTransitionRange(trigger.getPos(), p.getPos())
                && InitializeComponents.PLAYER.get(p).currentTransition != null)) {
            trigger.sendMessage(Text.translatable("spb-revamped.door.busy"), true);
            return;
        }
        Vec3d landing = to == LEVEL2_BACKROOMS_LEVEL ? returnPoint(SPBRevamped.getExitSpawnRadius(world)) : to.getSpawnPos();
        state.beginTransitions(from.groupTransition(state, member -> new BackroomsLevel.LevelTransition(DURATION,
                (transfer, tick) -> {
                    if (member.player instanceof ServerPlayerEntity player) {
                        if (tick == DURATION) {
                            player.sendMessage(Text.translatable("spb-revamped.door.leaving",
                                    Text.translatable("spb-revamped.arrived." + to.getLevelId())), true);
                            SPBRevamped.sendPersonalPlaySoundPacket(player, SoundEvents.BLOCK_IRON_DOOR_CLOSE, .65f, .75f);
                        }
                        if (tick == 6) SPBRevamped.sendBlackScreenPacket(player, 13, false, false);
                    }
                }, new BackroomsLevel.CrossDimensionTeleport(member, landing, from, to), (transfer, tick) -> {})));
    }

    public static boolean isBranch(BackroomsLevel.CrossDimensionTeleport transfer) {
        return transfer.from() instanceof InteriorLevel || transfer.to() instanceof InteriorLevel
                || transfer.from() instanceof DeepLevel || transfer.to() instanceof DeepLevel;
    }

    /** 只在服务端即将传送时读取已生成的目标区块，绝不在区块规划线程读世界。 */
    public static @Nullable Vec3d safeLanding(ServerWorld world, Vec3d requested, Vec3d fallback) {
        Vec3d firstSafe = null;
        for (Vec3d center : requested.equals(fallback) ? new Vec3d[]{requested} : new Vec3d[]{requested, fallback}) {
            for (int dz : new int[]{0, 1, -1, 2, -2}) {
                for (int dx : new int[]{0, 1, -1}) {
                    Vec3d p = center.add(dx, 0, dz);
                    var feet = BlockPos.ofFloored(p);
                    world.getChunk(feet);
                    var box = new Box(p.x - .3, p.y, p.z - .3, p.x + .3, p.y + 1.8, p.z + .3);
                    if (world.isSpaceEmpty(box) && !world.isSpaceEmpty(box.offset(0, -.1, 0))
                            && world.getFluidState(feet).isEmpty() && world.getFluidState(feet.up()).isEmpty()) {
                        // 先到的队友已经属于目标维度。同一 tick 按顺序选择空位，尽量不把整队堆在同一点。
                        // 极大队伍用尽入口空间时允许短时重叠，仍不让最后一人落单或进入墙内。
                        if (firstSafe == null) firstSafe = p;
                        if (world.getPlayers().stream().noneMatch(other -> other.isAlive() && !other.isSpectator()
                                && other.getBoundingBox().intersects(box))) return p;
                    }
                }
            }
        }
        return firstSafe;
    }
}
