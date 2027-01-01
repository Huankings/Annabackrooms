package annina.entity.deep;

import annina.SPBRevamped;
import annina.init.ModDamageTypes;
import annina.init.ModSounds;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

/**
 * 焦油和牧蛇都是定点遭遇：观察、预警、一次命中、撤回。
 * 只持有当前已加载的目标，不骑乘、不改游戏模式、不锁键。救援、死亡和断线都无须跨帧恢复玩家输入。
 */
final class Ambush extends DeepCreature.Behavior {
    private final boolean tar;
    private int stage, struggling;
    private boolean previousSneak;
    private Vec3d aim;

    Ambush(DeepCreature creature) {
        super(creature);
        tar = creature.species() == DeepSpecies.TAR;
    }

    @Override void hit() {
        if (tar && stage > 0) release(true);
    }

    private void release(boolean saved) {
        mob.setTarget(null);
        mob.act(tar ? saved ? "break" : "retract" : "hide");
        stage = struggling = 0;
        previousSneak = false;
        cooldown = tar ? 110 : 32;
    }

    @Override void tick(ServerWorld world) {
        mob.setVelocity(Vec3d.ZERO);
        if (cooldown > 0) {
            if (--cooldown == 0 && !tar && mob.natural()) mob.discard();
            if (tar && cooldown == 75) mob.act("retract");
            return;
        }
        if (stage == 0) {
            var p = closest(world, tar ? 3.8 : 21, mob::canSee);
            if (p == null) {
                mob.act(tar ? "idle" : "coil");
                if (mob.natural() && !tar && mob.age > 300) mob.discard();
                return;
            }
            mob.setTarget(p);
            stage = 1;
            aim = p.getPos();
            face(aim.subtract(mob.getPos()), 180);
            mob.act(tar ? "emerge" : "bore");
            mob.playSound(tar ? ModSounds.TAR_BURST : ModSounds.BORE_QUAKE, 1.1f, .91f);
            p.sendMessage(Text.translatable("spb-revamped.deep." + (tar ? "tar" : "tremor")), true);
            if (!tar && p instanceof ServerPlayerEntity viewer) SPBRevamped.sendCameraShakePacket(viewer, 5, .2);
            return;
        }
        if (!(mob.getTarget() instanceof PlayerEntity player) || !valid(world, player)
                || mob.squaredDistanceTo(player) > (tar ? 17 : 576) || !mob.canSee(player)) {
            release(false);
            return;
        }
        stage++;
        if (tar) hands(player);
        else snake(player);
    }

    private void hands(PlayerEntity p) {
        if (stage == 28) {
            if (mob.squaredDistanceTo(p) > 3.1 * 3.1) { release(false); return; }
            mob.act("catch");
            p.sendMessage(Text.translatable("spb-revamped.deep.struggle"), true);
        }
        if (stage < 28) return;
        if (p.isSneaking() && !previousSneak) struggling++;
        previousSneak = p.isSneaking();
        if (struggling >= 3) { release(true); return; }
        if (stage == 52) mob.act("drag");
        Vec3d pull = mob.getPos().subtract(p.getPos()).multiply(1, 0, 1);
        if (pull.lengthSquared() > .18 && stage % 3 == 0) {
            p.addVelocity(pull.normalize().multiply(.11));
            p.velocityModified = true;
        }
        if (stage == 68 && pull.lengthSquared() <= 2.8)
            p.damage(ModDamageTypes.of(p.getWorld(), ModDamageTypes.TAR_POOL), 5);
        if (stage >= 82) release(false);
    }

    private void snake(PlayerEntity p) {
        if (stage == 27) mob.act("rise");
        if (stage == 54) mob.act("sense");
        if (stage == 88) mob.act("grin");
        if (stage <= 94) {
            // 探查期可转头，裂口后锁定方向。绕到岩后或横向移开即可闪避。
            aim = p.getPos();
            face(aim.subtract(mob.getPos()), 8);
        }
        if (stage == 119) mob.act("strike");
        if (stage == 128) {
            var axis = aim.subtract(mob.getPos()).normalize();
            var delta = p.getPos().subtract(mob.getPos());
            double distance = delta.dotProduct(axis);
            if (distance >= 0 && distance <= 9 && delta.subtract(axis.multiply(distance)).lengthSquared() < 4.4)
                mob.tryAttack(p);
        }
        if (stage >= 142) release(false);
    }
}
