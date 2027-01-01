package annina.entity.deep;

import annina.cca_stuff.InitializeComponents;
import annina.init.ModSounds;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 浅海依靠水声定位，深海以视觉追击。监听、威慑、冲刺、咬合和后撤以服务端 tick 为准。 */
final class OceanHunt extends DeepCreature.Behavior {
    private final boolean deep;
    private int warning, attack, retreat, exposure, lost;
    private Vec3d escape = Vec3d.ZERO;

    OceanHunt(DeepCreature mob) {
        super(mob);
        deep = mob.species() == DeepSpecies.DEEP;
    }

    private boolean inRange(PlayerEntity p) {
        double y = p.getEyeY();
        if (!p.isTouchingWater() || (deep ? y >= 100 || y < 27 : y < 100 || y > 162)) return false;
        // 水面静止可躲开远处听觉侦测。玩家的服务端 velocity 并非可靠的走路速度，使用前后坐标差。
        return deep || p.isSprinting() || p.isSwimming() || moving(p) || mob.squaredDistanceTo(p) < 8 * 8;
    }

    private static boolean moving(PlayerEntity p) {
        return InitializeComponents.PLAYER.get(p).exploration.moving();
    }

    private boolean countered(PlayerEntity p) {
        var state = InitializeComponents.PLAYER.get(p);
        if (!deep) return state.exploration.emittingPulse() && mob.squaredDistanceTo(p) < 28 * 28;
        if (!state.isFlashLightOn() || !p.canSee(mob) || mob.squaredDistanceTo(p) > 25 * 25) return false;
        // 巨兽头部偏离碰撞体中心，检查视锥内的胸部和头部，光源背向怪物时无效。
        Vec3d look = p.getRotationVec(1);
        Vec3d chest = mob.getBoundingBox().getCenter().subtract(p.getEyePos());
        Vec3d face = chest.add(Vec3d.fromPolar(0, mob.getYaw()).multiply(5.6));
        return look.dotProduct(chest.normalize()) > .92 || look.dotProduct(face.normalize()) > .94;
    }

    @Override void tick(ServerWorld world) {
        if (cooldown > 0) cooldown--;
        if (!mob.isTouchingWater()) {
            mob.setVelocity(0, -.12, 0);
            return;
        }
        if (retreat > 0) {
            // 光照或声脉冲生效时清掉待结算的攻击，短时间内不会立刻再次折返。
            retreat--;
            swim(escape, retreat > 50 ? .39 : .14, true);
            if (retreat == 45) mob.act(deep ? "turn" : "stroke");
            return;
        }
        PlayerEntity source = closest(world, 29, this::countered);
        if (source != null && ++exposure >= (deep ? 6 : 2)) {
            retreat = deep ? 115 : 98;
            escape = mob.getPos().subtract(source.getPos()).normalize();
            mob.setTarget(null);
            mob.act(deep ? "dazzle" : "pulse");
            mob.playSound(deep ? ModSounds.LEVIATHAN : ModSounds.HUNTER_CLICK, .72f, 1.42f);
            exposure = warning = attack = 0;
            return;
        }
        if (source == null) exposure = 0;
        var target = mob.getTarget() instanceof PlayerEntity p ? p : null;
        if (target != null && (!valid(world, target) || !target.isTouchingWater()
                || mob.squaredDistanceTo(target) > 46 * 46
                || (deep ? target.getEyeY() >= 100 || target.getEyeY() < 27 : target.getEyeY() < 100))) {
            target = null;
            mob.setTarget(null);
            attack = warning = 0;
        }
        if (target == null && mob.age % 5 == 0) {
            target = closest(world, deep ? 34 : 26, p -> inRange(p) && (!deep || mob.canSee(p)));
            if (target != null) {
                mob.setTarget(target);
                mob.act(deep ? "sight" : "listen");
                warning = deep ? 58 : 32;
                lost = 0;
                mob.playSound(deep ? ModSounds.LEVIATHAN : ModSounds.HUNTER_CLICK, 1.42f, .92f);
            }
        }
        if (target == null) {
            double a = mob.age * .012 + mob.getId();
            var aim = mob.home().add(8 * Math.sin(a), 3 * Math.sin(a * .6), 8 * Math.cos(a)).subtract(mob.getPos());
            mob.act(deep ? "drift" : aim.lengthSquared() > 18 ? "stroke" : "hover");
            swim(aim, .095, false);
            return;
        }
        var delta = target.getEyePos().subtract(mob.getBoundingBox().getCenter());
        boolean see = mob.canSee(target);
        if (see) lost = 0;
        else if (++lost > 24) {
            mob.setTarget(null);
            attack = warning = 0;
            return;
        }
        if (warning > 0) {
            if (--warning == 32 && deep) mob.act("warn");
            swim(delta, .065, false);
            return;
        }
        double reach = deep ? 7.9 : 2.05;
        if (attack > 0) {
            attack--;
            // 只有前方颌面可伤人，转身、离开领地、闪进山洞或隔开岩层均能打断。
            if (attack == (deep ? 12 : 10) && see && delta.length() < reach + .45
                    && Vec3d.fromPolar(0, mob.getYaw()).dotProduct(delta.normalize()) > (deep ? .52 : -.2))
                mob.tryAttack(target);
            swim(delta, .08, false);
            return;
        }
        if (cooldown == 0 && see && delta.length() <= reach && (!deep || Math.abs(delta.y) <= 4.2)) {
            attack = deep ? 30 : 25;
            cooldown = deep ? 73 : 55;
            mob.act(deep ? "bite" : "swipe");
        } else mob.act(deep ? "bolt" : "rush");
        swim(delta, delta.length() > reach * .78 ? (deep ? .36 : .31) : .04, false);
    }

    private void swim(Vec3d direction, double speed, boolean reverse) {
        double bottom = deep ? 27 : 100.1, top = deep ? 95.8 : 157.55;
        var velocity = mob.getVelocity().multiply(.53).add(direction.normalize().multiply(speed * .47));
        // 以整个躯干而非视点限制领地。强制掉头时不把模型尾部当作伤害来源。
        double dy = MathHelper.clamp(velocity.y, bottom - mob.getY(), top - mob.getY());
        mob.setVelocity(velocity.x, MathHelper.clamp(dy, -.39, .39), velocity.z);
        face(reverse && retreat > 65 ? direction.negate() : direction, deep ? 8 : 15);
    }
}
