package net.mysticalcreatures.client.brood;

import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.saint.SaintModel;
import org.jspecify.annotations.Nullable;

/** O corpo das aranhas: a cabeça segue o olhar por inteiro. A do brejo se desenha em duas vezes, para a folha das costas ter a cor da grama do lugar. */
final class BroodModel extends SaintModel {
    /** As peças de folha da aranha do brejo. */
    private static final String PAD = "lilypad_";
    private final @Nullable ModelPart head;
    /** A realista carrega meio corpo na cabeça: só vira um pouco. */
    private final boolean stiff;

    /** Com {@code pad}, só as folhas; sem, tudo menos elas. */
    BroodModel(String name, boolean pad) {
        super(name);
        this.stiff = this.parts.containsKey("Neck_molang");
        this.head = this.parts.get(this.stiff ? "Neck_molang" : "head");
        for (Map.Entry<String, ModelPart> part : this.parts.entrySet()) part.getValue().skipDraw = part.getKey().startsWith(PAD) != pad;
    }

    @Override
    protected void gaze(float yaw, float pitch) {
        if (this.head == null) return;
        if (this.stiff) {
            this.head.yRot += yaw * 0.4F;
            this.head.xRot += pitch * 0.4F;
        } else {
            this.head.yRot = yaw;
            this.head.xRot = pitch;
        }
    }
}
