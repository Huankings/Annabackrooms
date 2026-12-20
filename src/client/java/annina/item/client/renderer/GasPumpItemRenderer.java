package annina.item.client.renderer;

import annina.item.client.model.GasPumpItemModel;
import annina.item.custom.GasPumpItem;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public class GasPumpItemRenderer extends GeoItemRenderer<GasPumpItem> {
    public GasPumpItemRenderer() {
        super(new GasPumpItemModel());
    }
}