package annina.item.custom;

import annina.cca_stuff.InitializeComponents;
import annina.init.BackroomsLevels;
import annina.init.InteriorBlocks;
import net.minecraft.block.Block;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.List;

/** 潜水和探洞工具只接受原版使用动作，客户端预演挥手，服务端校验维度、落点、消耗和冷却。 */
public final class ExplorationGear extends Item {
    public enum Tool { PULSE, REEL, WARMER, MARKER, XENON }
    private final Tool tool;

    public ExplorationGear(Tool tool, int limit) {
        super(new Settings().maxCount(limit));
        this.tool = tool;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        var stack = user.getStackInHand(hand);
        var key = world.getRegistryKey();
        boolean sea = key == BackroomsLevels.LEVEL7_WORLD_KEY;
        boolean cave = key == BackroomsLevels.LEVEL8_WORLD_KEY;
        if (tool == Tool.MARKER || user.isSpectator() || !user.isAlive() || user.getItemCooldownManager().isCoolingDown(this))
            return TypedActionResult.pass(stack);
        boolean valid = switch (tool) {
            case PULSE, REEL -> sea;
            case WARMER -> sea || cave;
            case XENON -> cave;
            default -> false;
        };
        if (!valid) return TypedActionResult.pass(stack);
        if (user instanceof ServerPlayerEntity player) {
            var state = InitializeComponents.PLAYER.get(player);
            if (state.currentTransition != null || state.hasBeenCaptured()) return TypedActionResult.fail(stack);
            int delay = state.exploration.activate(player, tool);
            if (delay <= 0) return TypedActionResult.fail(stack);
            user.getItemCooldownManager().set(this, delay);
            if (tool == Tool.WARMER || tool == Tool.XENON) stack.decrementUnlessCreative(1, user);
        }
        return TypedActionResult.success(stack, world.isClient);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        if (tool != Tool.MARKER || context.getSide() != Direction.UP) return ActionResult.PASS;
        var world = context.getWorld();
        var user = context.getPlayer();
        if (world.getRegistryKey() != BackroomsLevels.LEVEL8_WORLD_KEY || user == null || !user.isAlive()
                || user.isSpectator() || !user.canModifyBlocks()) return ActionResult.PASS;
        var base = context.getBlockPos();
        var pos = base.up();
        // 不能覆盖水面、出口、原路标或密闭的设备。可回收物不占碰撞体，不给玩家搭柱跳层。
        if (!world.getBlockState(pos).isAir() || !world.getBlockState(base).isSideSolidFullSquare(world, base, Direction.UP)
                || !user.canPlaceOn(pos, Direction.UP, context.getStack()) || !world.canPlayerModifyAt(user, pos))
            return ActionResult.FAIL;
        if (!world.isClient && world.setBlockState(pos, InteriorBlocks.fixture("marker_lamp")
                .generated(context.getHorizontalPlayerFacing().getOpposite(), 0), Block.NOTIFY_ALL)) {
            context.getStack().decrementUnlessCreative(1, user);
        }
        return ActionResult.success(world.isClient);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> list, TooltipType type) {
        list.add(Text.translatable(getTranslationKey() + ".tooltip", Text.keybind("key.use")).formatted(Formatting.AQUA));
    }
}
