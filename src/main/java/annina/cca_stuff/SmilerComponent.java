package annina.cca_stuff;

import annina.entity.custom.SmilerEntity;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;
import org.ladysnake.cca.api.v3.component.tick.ClientTickingComponent;
import net.minecraft.nbt.NbtCompound;

public class SmilerComponent implements AutoSyncedComponent, ClientTickingComponent {
    private final SmilerEntity smiler;
    private Integer randomTexture;
    private boolean shouldDisappear;
    private float opacity;
    private float maxOpacity;
    private int tick;

    public SmilerComponent(SmilerEntity smiler) {
        this.smiler = smiler;
        this.shouldDisappear = false;
        this.opacity = 0.0f;
        this.tick = 20;
        this.randomTexture = 1;
    }


    public void setRandomTexture(Integer randomTexture) {
        this.randomTexture = randomTexture;
    }
    public int getRandomTexture(){
        return this.randomTexture;
    }

    public boolean shouldDisappear() {
        return shouldDisappear;
    }
    public void setShouldDisappear(boolean shouldDisappear) {
        this.shouldDisappear = shouldDisappear;
    }

    public float getOpacity() {
        return opacity;
    }

    public void sync() {
        InitializeComponents.SMILER.sync(this.smiler);
    }

    @Override
    public void readFromNbt(NbtCompound tag, net.minecraft.registry.RegistryWrapper.WrapperLookup registries) {
        this.randomTexture = tag.getInt("randomTexture");
        this.shouldDisappear = tag.getBoolean("shouldDisappear");
    }

    @Override
    public void writeToNbt(NbtCompound tag, net.minecraft.registry.RegistryWrapper.WrapperLookup registries) {
        tag.putInt("randomTexture", this.randomTexture);
        tag.putBoolean("shouldDisappear", this.shouldDisappear);
    }

    @Override
    public void clientTick() {
        if (shouldDisappear) {
            tick = Math.max(0, tick - 1);
            opacity = maxOpacity * tick / 20.0f;
        } else {
            opacity = Math.min(smiler.age / 30.0f, 1.0f);
            maxOpacity = opacity;
        }
    }
    
}
