package annina.mixin.soundphysicsremasteredcompat;

import annina.block.SprintBlockSoundGroup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


import com.sonicether.soundphysics.config.blocksound.BlockDefinition;
import com.sonicether.soundphysics.config.blocksound.BlockSoundTypeDefinition;
import java.util.Map;

@Mixin(targets = "com.sonicether.soundphysics.config.ReflectivityConfig")
@Pseudo
public abstract class SFRReflectivityMixin {
    @Inject(method = "addDefaults", at = @At("TAIL"), remap = false)
    private void addReflectivity(Map<BlockDefinition, Float> map, CallbackInfo ci) {
        map.put(new BlockSoundTypeDefinition(SprintBlockSoundGroup.CARPET), 0.1F);
        map.put(new BlockSoundTypeDefinition(SprintBlockSoundGroup.CONCRETE), 1.5F);
        map.put(new BlockSoundTypeDefinition(SprintBlockSoundGroup.GRASS2), 0.1F);
    }
}
