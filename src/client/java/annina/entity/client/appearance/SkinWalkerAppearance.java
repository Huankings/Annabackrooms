package annina.entity.client.appearance;

import annina.entity.custom.SkinWalkerEntity;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * 一只替身一份客户端运动历史。不能按被模仿者的 UUID 共享披风运动，也不能拿旁观玩家的
 * 位置驱动替身。所有读写都在客户端游戏线程，异步任务只通过已完成的 future 交回结果。
 */
public final class SkinWalkerAppearance {
    /** 按实体对象隔离，移除、离层、断开和重载时主动清理。 */
    private static final Map<SkinWalkerEntity, SkinWalkerAppearance> ACTIVE = new IdentityHashMap<>();
    /** 皮肤供应器暂未返回披风时的最短重试间隔，单位毫秒，避免每帧请求离线皮肤。 */
    private static final long RETRY_MS = 30_000;
    /** 原版每刻向玩家位置靠近的比例，调大会减小披风惯性。 */
    private static final double FOLLOW = 0.25;
    /** 任意轴跳跃超过此格数视为传送，直接对齐，避免披风拉长。 */
    private static final double RESET_DISTANCE = 10;
    /** 原版步幅上限，单位为每刻水平位移格数。 */
    private static final float STRIDE_LIMIT = 0.1f;
    /** 原版步幅追赶速度，越大越快跟随实体运动。 */
    private static final float STRIDE_FOLLOW = 0.4f;

    private final UUID identity;
    private CompletableFuture<SkinTextures> request;
    private long retryAfter;
    private SkinTextures textures;
    /** 仅在近距离启用 3D 皮肤层时创建。随伪装身份、资源重载或离开世界一起失效。 */
    private SkinWalkerSkinLayers.SkinView skinView;
    private Vec3d previousCape;
    private Vec3d cape;
    private float previousStride;
    private float stride;

    private SkinWalkerAppearance(UUID identity, Vec3d position) {
        this.identity = identity;
        previousCape = cape = position;
    }

    public static SkinWalkerAppearance of(SkinWalkerEntity walker) {
        UUID id = walker.component.getTargetPlayerUUID();
        if (id == null) id = walker.getUuid();
        SkinWalkerAppearance state = ACTIVE.get(walker);
        if (state == null || !id.equals(state.identity)) {
            state = new SkinWalkerAppearance(id, walker.getPos());
            ACTIVE.put(walker, state);
        }
        return state;
    }

    public static void clear() { ACTIVE.clear(); }
    public static void remove(SkinWalkerEntity walker) { ACTIVE.remove(walker); }

    static SkinWalkerSkinLayers.SkinView skinView(SkinWalkerEntity walker) {
        SkinWalkerAppearance state = of(walker);
        if (state.skinView == null) state.skinView = new SkinWalkerSkinLayers.SkinView(walker);
        return state.skinView;
    }

    public SkinTextures resolve(SkinWalkerEntity walker) {
        // 撕裂动画仍需原皮肤和臂型，但不再需要六份立体网格，不能一直持有到真身消失。
        if (!walker.component.disguised()) skinView = null;
        MinecraftClient client = MinecraftClient.getInstance();
        var network = client.getNetworkHandler();
        var entry = network == null ? null : network.getPlayerListEntry(identity);
        var online = walker.getWorld().getPlayerByUuid(identity) instanceof AbstractClientPlayerEntity target ? target : null;
        SkinTextures live = online == null ? null : online.getSkinTextures();
        SkinTextures listed = entry == null ? null : entry.getSkinTextures();
        SkinTextures fallback = DefaultSkinHelper.getSkinTextures(identity);
        // 追踪范围外优先沿用玩家列表。下载未完成的默认皮肤不应盖掉已取得的真实皮肤或细手臂类型。
        SkinTextures base = live;
        if (base == null || base.texture().equals(fallback.texture())) base = listed;
        if (base == null || base.texture().equals(fallback.texture())) base = textures;
        if (base == null) base = fallback;
        SkinTextures withCape = live != null && live.capeTexture() != null ? live : listed;
        if (withCape == null || withCape.capeTexture() == null) withCape = textures;
        if (walker.component.getTargetPlayerUUID() != null &&
                (base.texture().equals(fallback.texture()) || withCape == null || withCape.capeTexture() == null)) {
            // 原版供应器也会经过当前客户端安装的皮肤补丁。未完成时继续画现有纹理，绝不 join/get 阻塞渲染。
            long now = Util.getMeasuringTimeMs();
            if (request == null && now >= retryAfter) {
                String name = walker.component.disguiseName();
                GameProfile profile = entry != null ? entry.getProfile() : online != null ? online.getGameProfile()
                        : name.isBlank() ? null : new GameProfile(identity, name);
                if (profile != null) {
                    request = client.getSkinProvider().fetchSkinTextures(profile).exceptionally(error -> null);
                }
                retryAfter = now + RETRY_MS;
            }
            if (request != null && request.isDone()) {
                SkinTextures loaded = request.getNow(null);
                request = null;
                if (loaded != null) {
                    if (base.texture().equals(fallback.texture())) base = loaded;
                    if (loaded.capeTexture() != null) withCape = loaded;
                }
            }
        }
        if (base.capeTexture() == null && withCape != null && withCape.capeTexture() != null) {
            base = new SkinTextures(base.texture(), base.textureUrl(), withCape.capeTexture(),
                    withCape.elytraTexture(), base.model(), base.secure());
        }
        return textures = base;
    }

    /** 在实体 tick 末推进一次。主视图、阴影和其他渲染遍数只插值，不能让披风随帧率加速。 */
    public static void tick(SkinWalkerEntity walker) {
        SkinWalkerAppearance state = of(walker);
        Vec3d pos = walker.getPos();
        Vec3d delta = pos.subtract(state.cape);
        if (Math.max(Math.abs(delta.x), Math.max(Math.abs(delta.y), Math.abs(delta.z))) > RESET_DISTANCE) {
            state.previousCape = state.cape = pos;
            state.previousStride = state.stride = 0;
            return;
        }
        state.previousCape = state.cape;
        state.cape = state.cape.lerp(pos, FOLLOW);
        double dx = pos.x - walker.prevX, dz = pos.z - walker.prevZ;
        float speed = walker.isOnGround() && !walker.isSwimming()
                ? Math.min(STRIDE_LIMIT, (float) Math.sqrt(dx * dx + dz * dz)) : 0;
        state.previousStride = state.stride;
        state.stride = MathHelper.lerp(STRIDE_FOLLOW, state.stride, speed);
    }

    public Vec3d cape(float partial) { return previousCape.lerp(cape, partial); }
    public float stride(float partial) { return MathHelper.lerp(partial, previousStride, stride); }
}
