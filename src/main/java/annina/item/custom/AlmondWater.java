package annina.item.custom;

import annina.cca_stuff.InitializeComponents;
import annina.mood.MoodRules;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;

import java.util.List;

/** 灰瓶用于补给和安抚普通飞蛾，绿瓶用于恢复疾跑。两个品种使用独立 ID，物品栏不会错误合并。 */
public final class AlmondWater extends Item {
    private final boolean green;

    public AlmondWater(boolean green) {
        super(new Settings().maxCount(8).food(new FoodComponent.Builder().alwaysEdible()
                .nutrition(green ? 2 : 5).saturationModifier(green ? .25f : .7f).build()));
        this.green = green;
    }

    @Override public UseAction getUseAction(ItemStack stack) { return UseAction.DRINK; }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        // 沿用原版完成饮用时的饱食度、统计、创造模式和扣瓶规则；中断使用不能提前恢复体力。
        ItemStack result = super.finishUsing(stack, world, user);
        if (user instanceof ServerPlayerEntity player) {
            var state = InitializeComponents.PLAYER.get(player);
            if (green) {
                state.setStamina(Math.min(300, state.getStamina() + 220));
                if (state.getStamina() > 200) state.setTired(false);
                state.sync();
            }
            state.exposure.coolDown();
            state.exploration.drink();
            // 仅在服务端完整饮用后恢复一次。灰瓶安抚飞蛾走实体交互，不经过 finishUsing。
            InitializeComponents.MOOD.get(player).drink(green);
        }
        return result;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable(getTranslationKey() + ".tooltip", Math.round(MoodRules.drinkGain(green) * 100))
                .formatted(green ? Formatting.GREEN : Formatting.GRAY));
    }
}
