package net.mysticalcreatures.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;

/** Modelo que se mexe por código, como os do 1.12 (o Mo'Creatures): a pose é a conta do original, e não um arquivo de animação. */
public abstract class CodedModel extends EntityModel<CreatureRenderState> {
    protected static final float RAD = (float) (Math.PI / 180.0);

    protected CodedModel(ModelPart root) {
        super(root);
    }

    /** A parte com este nome, em qualquer nível. */
    protected final ModelPart part(String name) {
        for (ModelPart part : this.root.getAllParts()) {
            if (part.hasChild(name)) return part.getChild(name);
        }
        throw new IllegalArgumentException("o modelo não tem a parte " + name);
    }

    protected final ModelPart[] parts(String... names) {
        ModelPart[] parts = new ModelPart[names.length];
        for (int i = 0; i < names.length; i++) parts[i] = this.part(names[i]);
        return parts;
    }

    protected static void show(boolean visible, ModelPart... parts) {
        for (ModelPart part : parts) part.visible = visible;
    }

    @Override
    public void setupAnim(CreatureRenderState state) {
        super.setupAnim(state);
        this.pose(state, state.walkAnimationPos, state.walkAnimationSpeed, state.ageInTicks, state.yRot, state.xRot);
    }

    /** A conta do {@code setRotationAngles} do original: passo, força do passo, idade em ticks e o olhar em graus. */
    protected abstract void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch);
}
