package annina.block.custom;

import annina.init.InteriorBlocks.Fixture;
import annina.init.InteriorBlocks.Kind;
import annina.world.levels.BranchRoutes;
import net.minecraft.block.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.*;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * 室内设施使用普通区块网格批量烘焙。每一格有自己的模型、朝向及碰撞框，无需逐帧绘制整间样板房。
 * 正面朝南时，编号从西北底角起按 X、Z、Y 递增。结构旋转只改变朝向，不改变部件编号。
 */
public class FixtureBlock extends Block {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    public static final IntProperty STOCK = Properties.CHARGES;
    public static final BooleanProperty OPEN = Properties.OPEN;
    private static final IntProperty PAIR = IntProperty.of("part", 0, 1);
    private static final IntProperty THREE = IntProperty.of("part", 0, 2);
    private static final IntProperty FOUR = IntProperty.of("part", 0, 3);
    private static final IntProperty SIX = IntProperty.of("part", 0, 5);
    private static final IntProperty EIGHT = IntProperty.of("part", 0, 7);
    private static final IntProperty NINE = IntProperty.of("part", 0, 8);
    private static final IntProperty TWELVE = IntProperty.of("part", 0, 11);

    // 立柱、帐篷和神殿只登记真实占地的状态范围，普通装饰不产生额外状态。
    private static final IntProperty SIXTEEN = IntProperty.of("part", 0, 15);
    private static final IntProperty TWENTY = IntProperty.of("part", 0, 19);
    private static final IntProperty TWENTY_FOUR = IntProperty.of("part", 0, 23);
    private static final IntProperty TWENTY_EIGHT = IntProperty.of("part", 0, 27);
    private static final IntProperty FORTY_EIGHT = IntProperty.of("part", 0, 47);
    private static final IntProperty EIGHTY = IntProperty.of("part", 0, 79);

    private final Fixture spec;
    private final Kind kind;
    private final VoxelShape[][] shapes;

    protected FixtureBlock(Settings settings, Fixture spec) {
        super(settings);
        this.spec = spec;
        kind = spec.behavior();
        var state = getDefaultState().with(FACING, Direction.SOUTH);
        if (kind.isSupply()) state = state.with(STOCK, capacity());
        setDefaultState(state);
        shapes = new VoxelShape[spec.size()][4];
        // 预先将整个物件的包围盒裁剪到每格。碰撞检测时无需遍历邻居，路径搜索也能直接复用。
        for (int i = 0; i < spec.size(); i++) {
            for (Direction face : Direction.Type.HORIZONTAL) {
                shapes[i][face.getHorizontal()] = localShape(i, face);
            }
        }
    }

    public static FixtureBlock create(Settings settings, Fixture spec) {
        if (spec.behavior() == Kind.LAMP) return new InteriorLampBlock(settings, spec);
        if (spec.behavior().isSupply()) {
            if (spec.size() == 1) return new Supply(settings, spec);
            return new Supply(settings, spec) { protected IntProperty parts() { return PAIR; } };
        }
        if (spec.behavior().submerged()) {
            return switch (spec.size()) {
                case 1 -> new WetFixture(settings, spec);
                case 4 -> new WetFixture(settings, spec) { protected IntProperty parts() { return FOUR; } };
                case 6 -> new WetFixture(settings, spec) { protected IntProperty parts() { return SIX; } };
                case 12 -> new WetFixture(settings, spec) { protected IntProperty parts() { return TWELVE; } };
                default -> throw new IllegalArgumentException("未定义的水下设施尺寸 " + spec.size());
            };
        }
        if (spec.behavior() == Kind.SUITE) return new Suite(settings, spec);
        // Block 构造函数内立即调用 appendProperties，因此不能依赖尚未赋值的 spec 字段。
        // 每个子类仅声明自身用到的 part 取值，防止单格装饰无端生成十余种无效状态。
        return switch (spec.size()) {
            case 1 -> new FixtureBlock(settings, spec);
            case 2 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return PAIR; } };
            case 3 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return THREE; } };
            case 4 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return FOUR; } };
            case 6 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return SIX; } };
            case 8 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return EIGHT; } };
            case 9 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return NINE; } };
            case 12 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return TWELVE; } };
            case 16 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return SIXTEEN; } };
            case 20 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return TWENTY; } };
            case 24 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return TWENTY_FOUR; } };
            case 28 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return TWENTY_EIGHT; } };
            case 48 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return FORTY_EIGHT; } };
            case 80 -> new FixtureBlock(settings, spec) { protected IntProperty parts() { return EIGHTY; } };
            default -> throw new IllegalArgumentException("未定义的家具占格数 " + spec.size());
        };
    }

    @Nullable protected IntProperty parts() { return null; }
    public final Kind kind() { return kind; }
    public final Fixture spec() { return spec; }
    public final int part(BlockState state) { return parts() == null ? 0 : state.get(parts()); }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        if (parts() != null) builder.add(parts());
    }

    @Override
    protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return rotate(state, mirror.getRotation(state.get(FACING)));
    }

    private BlockPos offset(Direction face, int part) {
        return BlockPos.ORIGIN.offset(face.rotateYCounterclockwise(), part % spec.width())
                .offset(face, (part / spec.width()) % spec.depth()).up(part / (spec.width() * spec.depth()));
    }

    public final BlockPos root(BlockPos pos, BlockState state) {
        return pos.subtract(offset(state.get(FACING), part(state)));
    }

    /** 生成器已按区块裁剪多格结构，逐个设置朝向和部件，不能调用会修改邻居的 onPlaced。 */
    public final BlockState generated(Direction face, int part) {
        if (!spec.present(part)) throw new IllegalArgumentException("不存在的部件 " + part);
        return piece(getDefaultState().with(FACING, face), part);
    }

    private BlockState piece(BlockState base, int part) {
        return parts() == null ? base : base.with(parts(), part);
    }

    private static VoxelShape box(Direction face, double x, double y, double z, double x2, double y2, double z2) {
        if (x >= x2 || y >= y2 || z >= z2) return VoxelShapes.empty();
        return switch (face) {
            case SOUTH -> createCuboidShape(x, y, z, x2, y2, z2);
            case WEST -> createCuboidShape(16 - z2, y, x, 16 - z, y2, x2);
            case NORTH -> createCuboidShape(16 - x2, y, 16 - z2, 16 - x, y2, 16 - z);
            case EAST -> createCuboidShape(z, y, 16 - x2, z2, y2, 16 - x);
            default -> throw new IllegalArgumentException("家具只允许水平方向");
        };
    }

    private VoxelShape localShape(int index, Direction face) {
        if (!spec.present(index)) return VoxelShapes.empty();
        if (kind == Kind.STAIRS) {
            return VoxelShapes.union(createCuboidShape(0, 0, 0, 16, 8, 16), box(face, 0, 8, 0, 16, 16, 8));
        }
        var p = offset(Direction.SOUTH, index);
        var b = spec.bounds();
        return box(face, Math.max(0, b.get(0) - 16 * p.getX()), Math.max(0, b.get(1) - 16 * p.getY()),
                Math.max(0, b.get(2) - 16 * p.getZ()), Math.min(16, b.get(3) - 16 * p.getX()),
                Math.min(16, b.get(4) - 16 * p.getY()), Math.min(16, b.get(5) - 16 * p.getZ()));
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        // 铁梯占据风口前一格，玩家攀爬时射线应穿过横档点到后面的 02 盖板。
        // 保留创造模式的选取框，以便建图时移除单节梯子，攀爬能力由 climbable 标签判断。
        if (kind == Kind.CLIMB && context instanceof EntityShapeContext entityContext
                && entityContext.getEntity() instanceof PlayerEntity player && !player.isCreative())
            return VoxelShapes.empty();
        if (kind == Kind.SUITE && state.get(OPEN)) return box(state.get(FACING), 0, 0, 0, 2, 16, 16);
        return shapes[part(state)][state.get(FACING).getHorizontal()];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return spec.passable() ? VoxelShapes.empty() : getOutlineShape(state, world, pos, context);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        var facing = context.getHorizontalPlayerFacing().getOpposite();
        World world = context.getWorld();
        // 创造模式手放家具时先核对完整空间，不能用从属部件覆盖容器或在上限之外放出半个门。
        for (int i = 1; i < spec.size(); i++) {
            if (!spec.present(i)) continue;
            var pos = context.getBlockPos().add(offset(facing, i));
            if (world.isOutOfHeightLimit(pos) || !world.getWorldBorder().contains(pos)
                    || !world.getBlockState(pos).isReplaceable()) return null;
        }
        return getDefaultState().with(FACING, facing);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (world.isClient || part(state) != 0) return;
        for (int i = 1; i < spec.size(); i++) {
            if (!spec.present(i)) continue;
            var at = pos.add(offset(state.get(FACING), i));
            var child = piece(state, i);
            // 创造模式手放时分格判定水线，不能把底座的含水状态复制到海面以上。
            if (kind.submerged()) child = WetFixture.preserveWater(child, world, at);
            world.setBlockState(at, child, NOTIFY_ALL);
        }
    }

    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient) {
            BlockPos base = root(pos, state);
            for (int i = 0; i < spec.size(); i++) {
                if (i == part(state) || !spec.present(i)) continue;
                BlockPos other = base.add(offset(state.get(FACING), i));
                var piece = world.getBlockState(other);
                // 仅清理仍属于本件家具的部分，不误删被管理员替换过的方块。
                if (piece.isOf(this) && piece.get(FACING) == state.get(FACING) && part(piece) == i) {
                    world.removeBlock(other, false);
                }
            }
        }
        return super.onBreak(world, pos, state, player);
    }

    private int capacity() {
        return switch (kind) {
            case VENDING -> 4;
            case COOLER -> 3;
            case FOUNTAIN -> 1;
            default -> 0;
        };
    }

    private static class Supply extends FixtureBlock {
        Supply(Settings settings, Fixture spec) { super(settings, spec); }

        @Override
        protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            super.appendProperties(builder);
            builder.add(STOCK);
        }
    }

    private static final class Suite extends FixtureBlock {
        Suite(Settings settings, Fixture spec) { super(settings, spec); }

        @Override protected IntProperty parts() { return PAIR; }
        @Override
        protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            super.appendProperties(builder);
            builder.add(OPEN);
        }
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity user, BlockHitResult hit) {
        if (!kind.isExit() && !kind.isSupply() && !kind.interactive() && kind != Kind.SUITE && kind != Kind.PHONE && kind != Kind.MAHJONG) {
            return ActionResult.PASS;
        }
        if (!(world instanceof ServerWorld server) || !(user instanceof ServerPlayerEntity player)) return ActionResult.SUCCESS;
        if (!player.isAlive() || player.isSpectator()) return ActionResult.PASS;
        BlockPos base = root(pos, state);
        BlockState lower = world.getBlockState(base);
        if (!lower.isOf(this) || part(lower) != 0 || lower.get(FACING) != state.get(FACING)) return ActionResult.FAIL;
        if (kind.isExit()) {
            BranchRoutes.use(player, kind, pos);
        } else if (kind.interactive()) {
            annina.cca_stuff.InitializeComponents.PLAYER.get(player).exploration.use(player, base, kind);
        } else if (kind.isSupply()) {
            dispense(server, base, lower, player);
        } else if (kind == Kind.SUITE) {
            BlockState upper = world.getBlockState(base.up());
            if (!upper.isOf(this) || part(upper) != 1 || upper.get(FACING) != state.get(FACING)) return ActionResult.FAIL;
            boolean open = !lower.get(OPEN);
            // 把上下扇门作为一次交互写回。客户端只显示服务端同步的门状态。
            server.setBlockState(base, lower.with(OPEN, open), NOTIFY_ALL);
            server.setBlockState(base.up(), upper.with(OPEN, open), NOTIFY_ALL);
            server.playSound(null, base, open ? SoundEvents.BLOCK_WOODEN_DOOR_OPEN : SoundEvents.BLOCK_WOODEN_DOOR_CLOSE,
                    SoundCategory.BLOCKS, .8f, .8f);
        } else if (kind == Kind.PHONE) {
            server.playSound(null, base, SoundEvents.BLOCK_BELL_USE, SoundCategory.BLOCKS, .4f, 1.8f);
            player.playSoundToPlayer(annina.init.ModSounds.HOTEL_WHISPER, SoundCategory.AMBIENT, .6f, .87f);
            player.sendMessage(Text.translatable("spb-revamped.hotel.line"), true);
        } else {
            player.sendMessage(Text.translatable("spb-revamped.hotel.game"), true);
            var away = player.getPos().subtract(base.toCenterPos()).multiply(1, 0, 1).normalize().multiply(.38);
            player.addVelocity(away);
            player.velocityModified = true;
        }
        return ActionResult.CONSUME;
    }

    private void dispense(ServerWorld world, BlockPos base, BlockState lower, ServerPlayerEntity player) {
        int stock = lower.get(STOCK);
        if (stock == 0) {
            player.sendMessage(Text.translatable("spb-revamped.office.empty"), true);
            return;
        }
        // 库存属于世界中的机器。上下两格都从底座读，先扣库存再交付，避免同时取物或重进后刷物品。
        if (!world.setBlockState(base, lower.with(STOCK, stock - 1), NOTIFY_LISTENERS)) return;
        if (spec.size() == 2) {
            BlockState upper = world.getBlockState(base.up());
            if (upper.isOf(this) && part(upper) == 1) {
                world.setBlockState(base.up(), upper.with(STOCK, stock - 1), NOTIFY_LISTENERS);
            }
        }
        var item = switch (kind) {
            case VENDING -> switch (stock) {
                case 3 -> annina.init.ModItems.GREEN_ALMOND_WATER;
                case 1 -> annina.init.ModItems.CANNED_FOOD;
                default -> annina.init.ModItems.ALMOND_WATER;
            };
            default -> annina.init.ModItems.ALMOND_WATER;
        };
        player.getInventory().offerOrDrop(new ItemStack(item));
        player.sendMessage(Text.translatable("spb-revamped.office.stock", item.getName(), stock - 1), true);
        world.playSound(null, base, kind == Kind.VENDING ? SoundEvents.BLOCK_DISPENSER_DISPENSE
                : SoundEvents.ITEM_BOTTLE_FILL, SoundCategory.BLOCKS, .6f, .9f);
    }

    @Override
    protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
        if (entity instanceof ServerPlayerEntity player && (kind == Kind.SLUDGE || kind == Kind.CABLE)) {
            // 无碰撞装饰仍能收到接触回调。按玩家节流，跨越两块相邻黑液时不能在同一 tick 重复结算。
            annina.cca_stuff.InitializeComponents.PLAYER.get(player).exposure.contact(player, pos, kind);
        }
    }

    @Override
    public void onSteppedOn(World world, BlockPos pos, BlockState state, Entity entity) {
        super.onSteppedOn(world, pos, state, entity);
        if (kind != Kind.BELT || entity.isSneaking() || entity.isSpectator()) return;
        // 和原版传送带类方块一样，两端都预测位移。停电后轮轴停转，蹲下可站稳。
        if (!InteriorLampBlock.powered(world)) return;
        Direction face = state.get(FACING);
        entity.addVelocity(face.getOffsetX() * .042, 0, face.getOffsetZ() * .042);
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (kind == Kind.VENT_BUBBLE && !state.getFluidState().isEmpty()) {
            world.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, pos.getX() + random.nextDouble(), pos.getY() + .7,
                    pos.getZ() + random.nextDouble(), 0, .08, 0);
            return;
        }
        // 纯视觉粒子由客户端在近处采样，实际伤害、汽阀开合和停电均取服务端的状态。
        if (kind == Kind.CABLE && InteriorLampBlock.powered(world)) {
            world.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + .5, pos.getY() + .05, pos.getZ() + .5,
                    random.nextGaussian() * .04, -.025, random.nextGaussian() * .04);
        } else if (kind == Kind.STEAM && part(state) == 2) {
            var p = pos.offset(state.get(FACING)).toCenterPos();
            world.addParticle(ParticleTypes.CLOUD, p.x, p.y, p.z, 0, .03, 0);
        } else if (kind == Kind.SLUDGE) {
            world.addParticle(ParticleTypes.MYCELIUM, pos.getX() + random.nextDouble(), pos.getY() + .04,
                    pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
    }
}
