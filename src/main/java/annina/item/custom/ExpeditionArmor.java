package annina.item.custom;

import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterials;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** 使用标准头部和胸部槽，耐久由原版处理。只有实际穿戴者获得防护，放在背包中不会生效。 */
public final class ExpeditionArmor extends ArmorItem {
    public ExpeditionArmor(Type type) {
        super(ArmorMaterials.LEATHER, type, new Settings().maxDamage(type.getMaxDamage(12)));
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> list, TooltipType type) {
        list.add(Text.translatable(getTranslationKey() + ".tooltip").formatted(Formatting.AQUA));
    }
}
