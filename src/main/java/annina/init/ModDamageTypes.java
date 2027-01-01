package annina.init;

import annina.SPBRevamped;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

public class ModDamageTypes {
    public static final RegistryKey<DamageType> ACID_WATER = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of(SPBRevamped.MOD_ID, "acid_water"));
    public static final RegistryKey<DamageType> SMILER = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of(SPBRevamped.MOD_ID, "smiler"));

    public static final RegistryKey<DamageType> SLUDGE = interior("black_sludge");
    public static final RegistryKey<DamageType> CABLE = interior("exposed_wire");
    public static final RegistryKey<DamageType> WINDOW = interior("occupied_window");
    public static final RegistryKey<DamageType> STEAM = interior("boiler_steam");

    public static final RegistryKey<DamageType> HYPOTHERMIA = interior("hypothermia");
    public static final RegistryKey<DamageType> FOUL_AIR = interior("foul_air");
    public static final RegistryKey<DamageType> SHARP_ROCK = interior("sharp_rock");
    public static final RegistryKey<DamageType> CAVE_HEAT = interior("cave_heat");
    public static final RegistryKey<DamageType> ROCKFALL = interior("rockfall");
    public static final RegistryKey<DamageType> TAR_POOL = interior("tar_pool");

    private static RegistryKey<DamageType> interior(String id) {
        return RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of(SPBRevamped.MOD_ID, id));
    }

    public static DamageSource of(World world, RegistryKey<DamageType> key){
        return new DamageSource(world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(key));
    }

}
