package net.mysticalcreatures.client.small;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.saint.SaintModel;
import org.jspecify.annotations.Nullable;

/** Os corpos do Creatures and Beasts, do Ribbits e das abelhas: só gira a cabeça quem tem a peça do olhar, e quem segura algo diz onde. */
public final class SmallModel extends SaintModel {
    private final @Nullable ModelPart turn, spear;
    /** O filhote do iéti anda deitado: a cabeça dele vira pelo outro eixo. */
    private final boolean prone;
    private final List<ModelPart> holder = new ArrayList<>();
    /** As peças da armadura da abelha, na ordem do elmo às botas, e a flor dela. */
    private final List<List<ModelPart>> worn = new ArrayList<>();

    public SmallModel(String name) {
        super(name);
        this.turn = this.parts.get("head_rotation");
        this.spear = this.parts.get("spear");
        this.prone = name.equals("cnb_yeti_baby");
        for (String part = this.parts.containsKey("itemHolder") ? "itemHolder" : "ItemHolder"; this.parts.containsKey(part); part = this.tree.getOrDefault(part, "")) this.holder.addFirst(this.parts.get(part));
        if (this.parts.keySet().stream().noneMatch(part -> part.startsWith("armor0"))) return;
        for (int i = 0; i < 4; i++) {
            String piece = "armor" + i;
            this.worn.add(this.parts.entrySet().stream().filter(part -> part.getKey().startsWith(piece)).map(java.util.Map.Entry::getValue).toList());
        }
    }

    @Override
    public void setupAnim(CreatureRenderState state) {
        super.setupAnim(state);
        if (this.spear != null) this.spear.visible = state.ice.saint.armed;
        for (int i = 0; i < this.worn.size(); i++) for (ModelPart part : this.worn.get(i)) part.visible = (state.ice.weapon & 1 << i) != 0;
    }

    @Override
    protected void gaze(float yaw, float pitch) {
        if (this.turn == null) return;
        this.turn.xRot = pitch;
        if (this.prone) this.turn.zRot = -yaw;
        else this.turn.yRot = yaw;
    }

    /** Leva o desenho até onde fica o que ela segura; {@code false} = esta não segura nada. */
    boolean toHolder(PoseStack poseStack) {
        if (this.holder.isEmpty()) return false;
        this.root().translateAndRotate(poseStack);
        for (ModelPart part : this.holder) part.translateAndRotate(poseStack);
        return true;
    }
}
