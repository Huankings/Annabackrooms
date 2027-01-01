package annina.entity.deep;

import annina.init.ModSounds;
import annina.world.generation.chunk_generator.CaveMap;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** 微光向导只示意、不强制传送。玩家掉队时原地等候；接近岔路毒区时改变动作。 */
final class Guide extends DeepCreature.Behavior {
    private int call, idle;

    Guide(DeepCreature mob) { super(mob); }

    @Override void tick(ServerWorld world) {
        var p = world.getClosestPlayer(mob, 17);
        if (call > 0) call--;
        if (p == null || !p.isAlive() || p.isSpectator()) {
            mob.act("hover");
            glide(mob.home().add(0, .2 * Math.sin(mob.age * .08), 0).subtract(mob.getPos()), .06, .65);
            return;
        }
        var at = mob.getBlockPos();
        var delta = CaveMap.guideGoal(world, at).toCenterPos().subtract(mob.getPos());
        boolean danger = !world.getEntitiesByClass(DeepCreature.class, mob.getBoundingBox().expand(9),
                other -> other.isAlive() && other.species() != DeepSpecies.GUIDE).isEmpty();
        if (danger) {
            mob.act("warn");
            mob.setVelocity(0, 0, 0);
            return;
        }
        if (mob.squaredDistanceTo(p) > 7.5 * 7.5 || Math.abs(at.getX() - CaveMap.road(CaveMap.seed(world), 72)) < 2) {
            mob.act("dance");
            double angle = mob.age * .071;
            glide(new Vec3d(-Math.cos(angle), .34 * Math.sin(angle), Math.sin(angle)), .047, .45);
            return;
        }
        if (call == 0) {
            call = 128;
            mob.playSound(ModSounds.GUIDE_FLICKER, .45f, 1.02f);
        }
        // 无法穿越实体岩层，轻微卡住后只在当前已加载洞内找一个有净空的相邻目标点。
        if (mob.horizontalCollision || mob.verticalCollision) idle++; else idle = 0;
        if (idle > 22) {
            Vec3d next = mob.getPos().add(delta.normalize().multiply(1.8)).add(0, .35, 0);
            if (world.isChunkLoaded(BlockPos.ofFloored(next)) && world.isSpaceEmpty(mob, mob.getBoundingBox().offset(next.subtract(mob.getPos())))) {
                mob.requestTeleport(next.x, next.y, next.z);
                mob.act("phase");
            }
            idle = 0;
            return;
        }
        mob.act(call > 82 ? "beckon" : "hover");
        glide(delta, .105, .46);
    }
}
