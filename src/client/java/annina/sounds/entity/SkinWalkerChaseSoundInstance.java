package annina.sounds.entity;

import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.SkinWalkerComponent;
import annina.entity.custom.SkinWalkerEntity;
import annina.init.ModSounds;
import foundry.veil.api.client.util.Easings;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;

public class SkinWalkerChaseSoundInstance extends MovingSoundInstance {
    private final SkinWalkerEntity entity;
    private final SkinWalkerComponent component;
    private boolean beginFade;
    private int ticksToFade = 80;

    public SkinWalkerChaseSoundInstance(SkinWalkerEntity entity) {
        super(ModSounds.SKINWALKER_CHASE, SoundCategory.HOSTILE, SoundInstance.createRandom());
        this.entity = entity;
        this.component = InitializeComponents.SKIN_WALKER.get(entity);
        this.setPosition(entity);
        this.repeat = true;
        this.repeatDelay = 0;
        this.volume = 100.0f;
    }

    @Override
    public boolean shouldAlwaysPlay() {
        return true;
    }

    @Override
    public boolean isRepeatable() {
        return true;
    }

    @Override
    public void tick() {
        if(this.entity.isRemoved()){
            this.beginFade = true;
        } else if(!this.component.isChasing()){
            this.beginFade = true;
        }

        if(this.component.isChasing() && this.beginFade){
            this.beginFade = false;
            this.ticksToFade = 80;
        }

        if(this.beginFade){
            this.ticksToFade--;
            this.volume = 10 * Easings.Easing.easeInSine.ease((float) this.ticksToFade/80);

            if(ticksToFade <= 0) {
                this.setDone();
            }
        }

        this.setPosition(this.entity);
    }

    private void setPosition(SkinWalkerEntity entity){
        this.x = entity.getX();
        this.y = entity.getY();
        this.z = entity.getZ();
    }
}
