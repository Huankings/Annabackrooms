package annina.world.levels;

import net.minecraft.util.math.Vec3d;
import org.junit.Test;

import static annina.world.levels.BackroomsLevel.GROUP_TRANSITION_RADIUS;
import static annina.world.levels.BackroomsLevel.withinTransitionRange;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 使用真实坐标测试同行边界，避免以后改成水平圆、方块取整或按区块选人。 */
public final class TransitionRangeTest {
    @Test
    public void includesTriggerAndExactBoundary() {
        Vec3d origin = new Vec3d(-16.25, 20.5, -0.5);
        assertTrue(withinTransitionRange(origin, origin));
        assertTrue(withinTransitionRange(origin, origin.add(GROUP_TRANSITION_RADIUS, 0, 0)));
        assertTrue(withinTransitionRange(origin, origin.add(0, -GROUP_TRANSITION_RADIUS, 0)));
        assertFalse(withinTransitionRange(Vec3d.ZERO, new Vec3d(0, 0, Math.nextUp(GROUP_TRANSITION_RADIUS))));
    }

    @Test
    public void usesSphereAroundTriggerOnly() {
        double radius = GROUP_TRANSITION_RADIUS;
        Vec3d nearby = new Vec3d(radius * 0.75, 0, 0);
        Vec3d distant = nearby.add(0, radius * 0.75, 0);
        assertTrue(withinTransitionRange(Vec3d.ZERO, nearby));
        assertTrue(withinTransitionRange(nearby, distant));
        assertFalse(withinTransitionRange(Vec3d.ZERO, distant));
    }
}
