package annina.entity.deep;

import annina.SPBRevamped;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.List;

/**
 * 注册、碰撞和动作共用一份表。美术工程中正向是 +Z，导出时已加 forward 骨骼，
 * 此处记录真实活动躯干的碰撞尺寸，细长尾部和探须不作为隔墙攻击的依据。
 */
public enum DeepSpecies {
    SHALLOW("shallow_hunter", .92f, 2.36f, 1, 65, 5, "shallows", "hover* listen stroke* rush* swipe pulse"),
    DEEP("deep_hunter", 4.3f, 4, 1, 180, 8, "deep", "drift* turn sight warn bolt* bite dazzle"),
    CRAWLER("camo_crawler", 1.18f, .94f, 1, 26, 5, "crawler", "rest* listen creep* scramble* flatten lunge retreat"),
    GUIDE("light_guide", .18f, .18f, .145f, 8, 0, "guide", "hover* dance* beckon warn* phase"),
    WRANGLER("wrangler", 2.35f, 2.45f, 1, 105, 7, "wrangler", "coil* bore* rise sense grin strike hide"),
    SPIDER("cave_arachnid", .88f, .49f, .53f, 15, 3, "arachnid", "idle* walk* run* warn bite back*"),
    TAR("tar_hands", 1.65f, 1.15f, 1, 32, 3, "tar", "idle* emerge catch drag break retract"),
    RAT("death_rat", .31f, .32f, .38f, 7, 2, "rat", "nose* alert walk* skitter* invert* nip");

    public final String id;
    public final float scale;
    public final float width;
    private final float height;
    private final double health, damage;
    private final List<String> labels = new ArrayList<>();
    private final List<RawAnimation> motions = new ArrayList<>();
    private EntityType<DeepCreature> type;

    DeepSpecies(String id, float width, float height, float scale, double health, double damage,
                String path, String animations) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.scale = scale;
        this.health = health;
        this.damage = damage;
        // 星号只在表内表示循环。一次性动作由服务端切换状态结束，不能在客户端反复触发伤害。
        for (var action : animations.split(" ")) {
            String label = action.replace("*", "");
            String key = "animation." + path + "." + label;
            labels.add(label);
            motions.add(action.endsWith("*") ? RawAnimation.begin().thenLoop(key) : RawAnimation.begin().thenPlayAndHold(key));
        }
    }

    int index(String action) {
        int i = labels.indexOf(action);
        if (i < 0) throw new IllegalArgumentException(id + " 没有动作 " + action);
        return i;
    }

    String label(int i) { return labels.get(i); }
    RawAnimation animation(int i) { return motions.get(i); }
    public boolean marine() { return this == SHALLOW || this == DEEP; }
    public EntityType<DeepCreature> type() { return type; }

    public static void register() {
        for (var species : values()) {
            var group = species == GUIDE ? SpawnGroup.AMBIENT : SpawnGroup.MONSTER;
            species.type = Registry.register(Registries.ENTITY_TYPE, Identifier.of(SPBRevamped.MOD_ID, species.id),
                    FabricEntityTypeBuilder.<DeepCreature>create(group, (type, world) -> new DeepCreature(type, world, species))
                            .dimensions(EntityDimensions.fixed(species.width, species.height))
                            .trackRangeBlocks(species.marine() ? 96 : 64).trackedUpdateRate(2).build());
            FabricDefaultAttributeRegistry.register(species.type, DeepCreature.createMobAttributes()
                    .add(EntityAttributes.GENERIC_MAX_HEALTH, species.health)
                    .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, species.damage)
                    .add(EntityAttributes.GENERIC_FOLLOW_RANGE, species.marine() ? 48 : 26)
                    .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, species == RAT ? .23 : .25));
        }
    }
}
