package annina.entity.ik.parts.ik_chains;

import annina.entity.ik.parts.Segment;
import annina.entity.ik.util.MathUtil;
import net.minecraft.util.math.Vec3d;

public class TargetReachingIKChain extends StretchingIKChain {
    public TargetReachingIKChain(double... lengths) {
        super(lengths);
    }

    public TargetReachingIKChain(Segment... segments) {
        super(segments);
    }

    @Override
    public Vec3d getStretchingPos(Vec3d target, Vec3d base) {
        Vec3d flatTargetDir = MathUtil.convertToFlatVector(target.subtract(base)).normalize();

        Vec3d newPos = base.add(flatTargetDir.multiply(this.getMaxLength())).add(0, this.getMaxLength(), 0);

        return newPos;
    }
}
