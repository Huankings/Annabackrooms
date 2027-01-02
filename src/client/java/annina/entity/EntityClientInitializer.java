package annina.entity;

import annina.SPBRevamped;
import annina.clientWrapper.ClientWrapper;
import annina.entity.client.SkinWalkerCapturedFlavorText;
import annina.entity.client.appearance.SkinWalkerAppearance;
import net.minecraft.client.MinecraftClient;
import annina.entity.ik.model.GeckoLib.MowzieModelFactory;
import annina.sounds.voicechat.VoiceClient;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class EntityClientInitializer {
    private EntityClientInitializer() {}

    public static void init() {
        EntityClientHooks.tickPlayer = component -> {
            if (component.player == MinecraftClient.getInstance().player && !component.hasBeenCaptured()) {
                SkinWalkerCapturedFlavorText.reset();
            }
            ClientWrapper.tickClientPlayerComponent(component);
        };
        EntityClientHooks.skinStep = ClientWrapper::skinWalkerPlayStepSound;
        EntityClientHooks.walkerStep = ClientWrapper::walkerPlayStepSound;
        EntityClientHooks.chase = ClientWrapper::handleSkinWalkerEntityClientSide;
        EntityClientHooks.disguiseTick = SkinWalkerAppearance::tick;
        EntityClientHooks.remove = walker -> {
            SkinWalkerAppearance.remove(walker);
            ClientWrapper.onRemoveSkinWalkerClientSide(walker);
        };
        GeckoLibUtil.addCustomBakedModelFactory(SPBRevamped.MOD_ID, new MowzieModelFactory());
        VoiceClient.init();
    }
}
