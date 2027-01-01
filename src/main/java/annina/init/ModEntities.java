package annina.init;

import annina.SPBRevamped;
import annina.entity.custom.HoundEntity;
import annina.entity.custom.DeathmothEntity;
import annina.entity.custom.SkinWalkerEntity;
import annina.entity.custom.SmilerEntity;
import annina.entity.custom.WalkerEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModEntities {
    // 采用模型的实际身高与翼展设置碰撞体；飞蛾的性别是实体类型的一部分。
    public static final EntityType<HoundEntity> HOUND = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(SPBRevamped.MOD_ID, "hound"),
            FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, HoundEntity::new)
                    .dimensions(EntityDimensions.fixed(.84f, 1.09f)).trackRangeBlocks(64).trackedUpdateRate(2).build());

    public static final EntityType<DeathmothEntity> FEMALE_DEATHMOTH = moth(true);
    public static final EntityType<DeathmothEntity> MALE_DEATHMOTH = moth(false);

    private static EntityType<DeathmothEntity> moth(boolean female) {
        return Registry.register(Registries.ENTITY_TYPE, Identifier.of(SPBRevamped.MOD_ID,
                        female ? "deathmoth_female" : "deathmoth_male"),
                FabricEntityTypeBuilder.<DeathmothEntity>create(SpawnGroup.MONSTER,
                                (type, world) -> new DeathmothEntity(type, world, female))
                        .dimensions(EntityDimensions.fixed(female ? .43f : .33f, female ? .24f : .2f))
                        .trackRangeBlocks(48).trackedUpdateRate(2).build());
    }

    public static final EntityType<SkinWalkerEntity> SKIN_WALKER_ENTITY = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(SPBRevamped.MOD_ID, "skin_walker"),
            FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, SkinWalkerEntity::new).dimensions(EntityDimensions.fixed(0.6f, 2.0f)).build());

    public static final EntityType<SmilerEntity> SMILER_ENTITY = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(SPBRevamped.MOD_ID, "smiler"),
            FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, SmilerEntity::new).dimensions(EntityDimensions.fixed(0.6f, 2.0f)).build());

    public static final EntityType<WalkerEntity> WALKER_ENTITY = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(SPBRevamped.MOD_ID, "walker"),
            FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, WalkerEntity::new).dimensions(EntityDimensions.fixed(2.0f, 2.0f)).build());
}
