package annina.cca_stuff;

import annina.SPBRevamped;
import annina.entity.custom.SkinWalkerEntity;
import annina.entity.custom.SmilerEntity;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentFactoryRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentInitializer;
import org.ladysnake.cca.api.v3.entity.RespawnCopyStrategy;
import org.ladysnake.cca.api.v3.world.WorldComponentFactoryRegistry;
import org.ladysnake.cca.api.v3.world.WorldComponentInitializer;
import net.minecraft.util.Identifier;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;

public class InitializeComponents implements EntityComponentInitializer, WorldComponentInitializer {
    public static final ComponentKey<PlayerComponent> PLAYER = ComponentRegistry.getOrCreate(Identifier.of(SPBRevamped.MOD_ID, "player"), PlayerComponent.class);
    /** 玩家私有理智的组件键，须与 fabric.mod.json 的预注册 ID 保持一致。 */
    public static final ComponentKey<MoodComponent> MOOD = ComponentRegistry.getOrCreate(Identifier.of(SPBRevamped.MOD_ID, "mood"), MoodComponent.class);
    public static final ComponentKey<WorldEvents> EVENTS = ComponentRegistry.getOrCreate(Identifier.of(SPBRevamped.MOD_ID, "events"), WorldEvents.class);
    public static final ComponentKey<SkinWalkerComponent> SKIN_WALKER = ComponentRegistry.getOrCreate(Identifier.of(SPBRevamped.MOD_ID, "skw"), SkinWalkerComponent.class);
    public static final ComponentKey<SmilerComponent> SMILER = ComponentRegistry.getOrCreate(Identifier.of(SPBRevamped.MOD_ID, "smi"), SmilerComponent.class);


    @Override
    public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
        registry.registerForPlayers(PLAYER, PlayerComponent::new, RespawnCopyStrategy.ALWAYS_COPY);
        // 背包备份跨死亡保留；理智只在无损重建时继承，keepInventory 也不能把零理智带到新生命。
        registry.registerForPlayers(MOOD, MoodComponent::new, RespawnCopyStrategy.LOSSLESS_ONLY);
        registry.registerFor(SkinWalkerEntity.class, SKIN_WALKER, SkinWalkerComponent::new);
        registry.registerFor(SmilerEntity.class, SMILER, SmilerComponent::new);
        // 正常离线时先清理替身和旁观视角。非正常停服则在下次登录时修正保存在 NBT 的玩家状态。
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var player = handler.player;
            EVENTS.get(player.getWorld()).releaseIfCaptured(player);
            MOOD.get(player).clearTransient();
            PLAYER.get(player).cancelTransition();
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            var player = handler.player;
            if (!EVENTS.get(player.getWorld()).isCapturedPlayer(player)) WorldEvents.restorePlayer(player);
            MOOD.get(player).sync();
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
            EVENTS.get(origin).releaseIfCaptured(player);
            MOOD.get(player).clearTransient();
            MOOD.get(player).sync();
            PLAYER.get(player).cancelTransition();
            // 个人导航、捕获与手电范围不能跟随跨维度命令漂移。旧层入口清理逻辑仍由原事件处理。
            if (destination.getRegistryKey() == annina.init.BackroomsLevels.LEVEL6_WORLD_KEY)
                PLAYER.get(player).setFlashLightOn(false);
            PLAYER.get(player).sync();
        });
    }

    @Override
    public void registerWorldComponentFactories(WorldComponentFactoryRegistry registry) {
        registry.register(EVENTS, WorldEvents::new);
    }
}
