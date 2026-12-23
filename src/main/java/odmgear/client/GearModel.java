package odmgear.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import odmgear.OdmGear;

/** Belt, winch on the small of the back, and a blade case with a gas cylinder on each thigh. */
public final class GearModel {
    static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(OdmGear.ID, "odm_gear"), "main");

    private GearModel() {}

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // HumanoidModel insists on all of these parts being present.
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, 9.5f, -2, 8, 2, 4, new CubeDeformation(0.4f))
                .texOffs(0, 8).addBox(-2.5f, 8.5f, 2.4f, 5, 4, 2)
                .texOffs(40, 0).addBox(-5, 9.5f, -3, 2, 2, 2)
                .texOffs(40, 0).addBox(3, 9.5f, -3, 2, 2, 2), PartPose.ZERO);
        root.addOrReplaceChild("right_leg", leg(false), PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", leg(true), PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static CubeListBuilder leg(boolean left) {
        return CubeListBuilder.create().mirror(left)
                .texOffs(24, 8).addBox(-2, 3, -2, 4, 1, 4, new CubeDeformation(0.3f))
                .texOffs(0, 16).addBox(left ? 2.3f : -5.3f, 1, -3.5f, 3, 4, 9)
                .texOffs(0, 32).addBox(left ? 2.8f : -4.8f, -1, -4, 2, 2, 10);
    }

    public static final class Extensions implements IClientItemExtensions {
        private HumanoidModel<LivingEntity> model;

        @Override
        public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot,
                HumanoidModel<?> original) {
            if (model == null) {
                model = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(LAYER));
            }
            return model;
        }
    }
}
