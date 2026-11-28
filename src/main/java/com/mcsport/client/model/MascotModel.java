package com.mcsport.client.model;

import com.mcsport.entity.MascotEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Reuses the vanilla player mesh for the mascot so it inherits the normal walk
 * cycle; only the team-coloured skin differs. No extra limb animation is needed
 * — the entity's idle hop already gives it life on the sideline.
 */
public class MascotModel extends HumanoidModel<MascotEntity> {

    public MascotModel(ModelPart root) {
        super(root);
    }

    @Override
    public void setupAnim(MascotEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
    }
}
