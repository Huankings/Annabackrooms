package annina.item.client.renderer;

import annina.SPBRevamped;
import annina.init.ModItems;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** 使用原版人体关节逐件套上审核过的装备，跑步、游泳和潜行时跟随当前玩家姿势。 */
public final class ExpeditionArmorRenderer implements ArmorRenderer {
    private enum Part {
        COAT, SLEEVE_L, SLEEVE_R, LEG_L, LEG_R, HELMET, MASK;
        final Identifier model = Identifier.of(SPBRevamped.MOD_ID, "equipment/" + name().toLowerCase(java.util.Locale.ROOT));
    }

    public static void register() {
        ModelLoadingPlugin.register(ctx -> {
            for (var part : Part.values()) ctx.addModels(part.model);
        });
        ArmorRenderer.register(new ExpeditionArmorRenderer(), ModItems.CAVING_SUIT, ModItems.RESPIRATOR);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider consumers, ItemStack stack, LivingEntity entity,
                       EquipmentSlot slot, int light, BipedEntityModel<LivingEntity> pose) {
        if (slot == EquipmentSlot.HEAD) {
            draw(Part.MASK, pose.head, 0, -3.7, -2.45, matrices, consumers, stack, light);
            return;
        }
        if (slot != EquipmentSlot.CHEST) return;
        draw(Part.COAT, pose.body, 0, 5.45, -.25, matrices, consumers, stack, light);
        draw(Part.SLEEVE_L, pose.rightArm, -1, 4, 0, matrices, consumers, stack, light);
        draw(Part.SLEEVE_R, pose.leftArm, 1, 4, 0, matrices, consumers, stack, light);
        if (entity.getEquippedStack(EquipmentSlot.LEGS).isEmpty()) {
            draw(Part.LEG_L, pose.rightLeg, -.31, 6, -.65, matrices, consumers, stack, light);
            draw(Part.LEG_R, pose.leftLeg, .31, 6, -.65, matrices, consumers, stack, light);
        }
        var helmet = entity.getEquippedStack(EquipmentSlot.HEAD);
        if (helmet.isEmpty() || helmet.isOf(ModItems.RESPIRATOR))
            draw(Part.HELMET, pose.head, 0, -7.4, -.6, matrices, consumers, stack, light);
    }

    private static void draw(Part part, ModelPart joint, double x, double y, double z, MatrixStack matrices,
                             VertexConsumerProvider buffers, ItemStack stack, int light) {
        var client = MinecraftClient.getInstance();
        // 烘焙模型由资源管理器持有，每次按 ID 解析而非保存上次 F3+T 前的旧贴图指针。
        var baked = client.getBakedModelManager().getModel(part.model);
        matrices.push();
        joint.rotate(matrices);
        matrices.translate(x / 16, y / 16, z / 16);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180));
        client.getItemRenderer().renderItem(stack, ModelTransformationMode.NONE, false, matrices, buffers,
                light, OverlayTexture.DEFAULT_UV, baked);
        matrices.pop();
    }

    @Override public boolean shouldRenderDefaultHeadItem(LivingEntity wearer, ItemStack stack) { return false; }
}
