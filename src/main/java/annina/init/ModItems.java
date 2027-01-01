package annina.init;

import annina.SPBRevamped;
import annina.item.custom.AlmondWater;
import annina.item.custom.ExpeditionArmor;
import annina.item.custom.ExplorationGear;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.BundleItem;
import annina.item.custom.Backshroom;
import annina.item.custom.CannedFood;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModItems {

    public static final Item BACKSHROOM = registerItem("backshroom",
            new Backshroom(new Item.Settings().food(ModFoodComponents.BACKSHROOM)));

    public static final Item CANNED_FOOD = registerItem("canned_food",
            new CannedFood(new Item.Settings().food(ModFoodComponents.CANNED_FOOD)));

    public static final Item ALMOND_WATER = registerItem("almond_water", new AlmondWater(false));
    public static final Item GREEN_ALMOND_WATER = registerItem("green_almond_water", new AlmondWater(true));

    public static final Item PULSE_BEACON = registerItem("pulse_beacon",
            new ExplorationGear(ExplorationGear.Tool.PULSE, 1));
    public static final Item DIVE_REEL = registerItem("dive_reel",
            new ExplorationGear(ExplorationGear.Tool.REEL, 1));
    public static final Item HAND_WARMER = registerItem("hand_warmer",
            new ExplorationGear(ExplorationGear.Tool.WARMER, 8));
    public static final Item CAVE_BEACON = registerItem("cave_beacon",
            new ExplorationGear(ExplorationGear.Tool.MARKER, 16));
    public static final Item XENON_MARBLE = registerItem("xenon_marble",
            new ExplorationGear(ExplorationGear.Tool.XENON, 8));
    public static final Item CAVING_SUIT = registerItem("caving_suit",
            new ExpeditionArmor(ArmorItem.Type.CHESTPLATE));
    public static final Item RESPIRATOR = registerItem("respirator",
            new ExpeditionArmor(ArmorItem.Type.HELMET));
    public static final Item FIELD_PACK = registerItem("field_pack",
            new BundleItem(new Item.Settings().maxCount(1).component(DataComponentTypes.BUNDLE_CONTENTS, BundleContentsComponent.DEFAULT)));

    private static Item registerItem(String name, Item item){
        return Registry.register(Registries.ITEM, Identifier.of(SPBRevamped.MOD_ID, name), item);
    }

    public static void registerModItems() {
        SPBRevamped.LOGGER.info("Registering Mod Items for " + SPBRevamped.MOD_ID);
    }
}
