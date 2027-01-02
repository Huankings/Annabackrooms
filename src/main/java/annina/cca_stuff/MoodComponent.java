package annina.cca_stuff;

import annina.init.BackroomsLevels;
import annina.init.ModDamageTypes;
import annina.mood.MoodRules;
import annina.mood.PlayerLifeState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;
import org.ladysnake.cca.api.v3.component.ComponentProvider;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;

import static annina.mood.MoodConstants.*;

/**
 * 理智与背包、体力分开保存。服务器只在 PlayerComponent 的笑魇判定处推进一次时间，
 * 客户端只读本人的校准值及饮用序号，不能通过通用布尔同步包写入理智或存活授权。
 */
public final class MoodComponent implements AutoSyncedComponent {
    private final PlayerEntity player;
    private final MoodRules.SmilerExposure exposure = new MoodRules.SmilerExposure();
    private double value = INITIAL;
    private GameMode debugMode;
    private boolean syncedOverride;
    private int drinkSequence;
    private boolean dirty;
    private int lastSyncTick;
    private boolean killing;

    public MoodComponent(PlayerEntity player) {
        this.player = player;
    }

    public double value() { return value; }
    public int drinkSequence() { return drinkSequence; }

    public boolean hasAliveOverride() {
        if (!(player instanceof ServerPlayerEntity server)) return syncedOverride;
        // 捕获身份以世界持有的实际替身为准。客户端能结束惊吓画面，不能借此撤销或伪造授权。
        return (debugMode != null && debugMode == server.interactionManager.getGameMode())
                || InitializeComponents.EVENTS.get(server.getWorld()).isCapturedPlayer(server);
    }

    public void setDebugAlive(boolean enabled) {
        if (!(player instanceof ServerPlayerEntity server)) return;
        debugMode = enabled ? server.interactionManager.getGameMode() : null;
        sync();
    }

    public void clearTransient() {
        debugMode = null;
        exposure.reset();
        syncedOverride = false;
        drinkSequence = 0;
    }

    public void afterRespawn(boolean lossless) {
        clearTransient();
        if (!lossless) value = RESPAWN;
        sync();
    }

    public double naturalChange() {
        if (!PlayerLifeState.participates(player)) return 0;
        var key = player.getWorld().getRegistryKey();
        return MoodRules.naturalChange(value, key == World.OVERWORLD, BackroomsLevels.isInBackrooms(key));
    }

    /** 主线程调用。停用期间保持已有数值，不能靠切创造、旁观刷新理智。 */
    public void tick(boolean backrooms, boolean staring) {
        if (!(player instanceof ServerPlayerEntity server)) return;
        if (debugMode != null && server.interactionManager.getGameMode() != debugMode) debugMode = null;
        if (hasAliveOverride() != syncedOverride) sync();
        if (!PlayerLifeState.participates(server)) {
            exposure.reset();
            return;
        }
        if (value <= MIN) return;
        double delta = MoodRules.naturalChange(value, server.getWorld().getRegistryKey() == World.OVERWORLD, backrooms);
        if (backrooms && staring) {
            delta -= exposure.add(server.age, SMILER_LOSS_PER_SECOND / TICKS_PER_SECOND, 0);
        }
        if (delta != 0) change(value + delta, false);
        if (dirty && server.age - lastSyncTick >= SYNC_INTERVAL_TICKS) sync();
    }

    /** 只在原版确实扣掉红心后进入。致命一击交给原版死亡或图腾逻辑，避免再次归因。 */
    public void onHealthLost(DamageSource source, float healthLost) {
        if (!(player instanceof ServerPlayerEntity server) || killing || value <= MIN
                || !BackroomsLevels.isInBackrooms(server.getWorld().getRegistryKey())
                || !PlayerLifeState.participates(server) || source.isOf(DamageTypes.GENERIC_KILL)) return;
        double loss = MoodRules.damageCost(healthLost);
        if (source.isOf(ModDamageTypes.SMILER)) loss = exposure.add(server.age, 0, loss);
        if (loss > 0) change(value - loss, true);
    }

    public void drink(boolean green) {
        if (!(player instanceof ServerPlayerEntity) || !PlayerLifeState.participates(player)
                || value <= MIN || value >= MAX) return;
        // 只有真实完成饮用且恢复了理智才递增序号。进档、指令和自然恢复不会制造上箭头。
        drinkSequence++;
        change(value + MoodRules.drinkGain(green), true);
    }

    public void setByCommand(double amount) {
        if (!(player instanceof ServerPlayerEntity)) return;
        exposure.reset();
        change(amount, true);
        resolveDeath();
    }

    private void change(double requested, boolean immediate) {
        double old = value;
        value = MoodRules.bound(requested);
        dirty |= old != value;
        if (immediate || MoodRules.crossedBoundary(old, value)) sync();
    }

    /**
     * 扣血回调仍处于原版 damage 调用栈内。统一在本服务刻末结算耗尽，
     * 避免嵌套伤害导致重复掉落或死因被覆盖。命令写零在命令线程直接结算。
     */
    public void resolveDeath() {
        if (value > MIN || killing || !(player instanceof ServerPlayerEntity server)
                || !PlayerLifeState.participates(server)) return;
        killing = true;
        try {
            // 先解除旁观镜头和语音限制，原版死亡结算才能使用玩家被捕获之前的模式。
            InitializeComponents.EVENTS.get(server.getWorld()).releaseIfCaptured(server);
            // 沿用原版 kill() 的伤害类型和伤害量，保留绕过无敌与不死图腾的规则。
            // 只为本次理智耗尽指定死因，避免近期攻击者改变提示，也不影响 /kill 的共享伤害源。
            DamageSource breakdown = new DamageSource(server.getDamageSources().genericKill().getTypeRegistryEntry()) {
                @Override
                public Text getDeathMessage(LivingEntity victim) {
                    return Text.translatable("death.attack.spb.mental_breakdown", victim.getDisplayName());
                }
            };
            server.damage(breakdown, Float.MAX_VALUE);
        } finally {
            killing = false;
        }
    }

    public void sync() {
        if (!(player instanceof ServerPlayerEntity server) || server.networkHandler == null) return;
        syncedOverride = hasAliveOverride();
        InitializeComponents.MOOD.syncWith(server, (ComponentProvider) server);
        lastSyncTick = server.age;
        dirty = false;
    }

    @Override public boolean shouldSyncWith(ServerPlayerEntity recipient) {
        return recipient != null && recipient == player;
    }

    @Override public void writeSyncPacket(RegistryByteBuf buf, ServerPlayerEntity recipient) {
        buf.writeDouble(value);
        buf.writeBoolean(hasAliveOverride());
        buf.writeVarInt(drinkSequence);
    }

    @Override public void applySyncPacket(RegistryByteBuf buf) {
        value = MoodRules.bound(buf.readDouble());
        syncedOverride = buf.readBoolean();
        drinkSequence = buf.readVarInt();
    }

    @Override public void writeToNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        tag.putDouble("mood", value);
    }

    @Override public void readFromNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        // 授权、注视纪录和动效只在当前会话有效。缺键的旧档不能被当作理智耗尽。
        clearTransient();
        value = tag.contains("mood", NbtElement.NUMBER_TYPE) ? MoodRules.bound(tag.getDouble("mood")) : INITIAL;
    }
}
