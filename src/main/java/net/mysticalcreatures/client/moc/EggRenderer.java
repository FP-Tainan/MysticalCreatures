package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.moc.MocEgg;

/** O ovo no chão: o MoCModelEgg, um cubo com quatro abas que o arredondam. */
public final class EggRenderer extends MobRenderer<MocEgg, LivingEntityRenderState, EggRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(MysticalCreatures.id("moc_egg"), "main");
    private static final Identifier TEXTURE = MysticalCreatures.id("textures/entity/moc/egg.png");

    public static final class Model extends EntityModel<LivingEntityRenderState> {
        public Model(ModelPart root) {
            super(root);
        }
    }

    public EggRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), 0.1F);
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("egg", CubeListBuilder.create()
                .texOffs(0, 0).addBox(0.0F, 20.0F, 0.0F, 3.0F, 3.0F, 3.0F)
                .texOffs(10, 0).addBox(0.5F, 19.5F, 0.5F, 2.0F, 1.0F, 2.0F)
                .texOffs(30, 0).addBox(0.5F, 22.5F, 0.5F, 2.0F, 1.0F, 2.0F)
                .texOffs(24, 0).addBox(-0.5F, 20.5F, 0.5F, 1.0F, 2.0F, 2.0F)
                .texOffs(18, 0).addBox(2.5F, 20.5F, 0.5F, 1.0F, 2.0F, 2.0F), PartPose.offset(-1.5F, 0.5F, -1.5F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state) {
        return TEXTURE;
    }
}
