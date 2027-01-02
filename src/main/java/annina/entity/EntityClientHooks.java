package annina.entity;

import annina.cca_stuff.PlayerComponent;
import annina.entity.custom.SkinWalkerEntity;
import annina.entity.ik.parts.sever_limbs.ServerLimb;
import java.util.function.Consumer;

// 服务端仅保留空回调，避免加载客户端的音效和渲染类。
public final class EntityClientHooks {
    private EntityClientHooks() {}

    public static Consumer<PlayerComponent> tickPlayer = player -> {};
    public static Consumer<ServerLimb> skinStep = limb -> {};
    public static Consumer<ServerLimb> walkerStep = limb -> {};
    public static Consumer<SkinWalkerEntity> chase = entity -> {};
    public static Consumer<SkinWalkerEntity> disguiseTick = entity -> {};
    public static Consumer<SkinWalkerEntity> remove = entity -> {};
}
