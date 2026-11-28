package com.mcsport.client.renderer;

import com.mcsport.McSport;
import com.mcsport.client.model.MascotModel;
import com.mcsport.entity.MascotEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders the team mascot with the vanilla player mesh wrapped in {@link MascotModel}
 * and the red/blue mascot skin chosen by the entity's supported-team colour.
 */
public class MascotRenderer extends HumanoidMobRenderer<MascotEntity, MascotModel> {

    public MascotRenderer(EntityRendererProvider.Context context) {
        super(context, new MascotModel(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(MascotEntity entity) {
        String colour = entity.getMascotTeam().name().toLowerCase(java.util.Locale.ROOT);
        return new ResourceLocation(McSport.MOD_ID, "textures/entity/mascot_" + colour + ".png");
    }
}
