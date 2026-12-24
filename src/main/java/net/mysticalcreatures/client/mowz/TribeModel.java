package net.mysticalcreatures.client.mowz;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.fangs.FangModel;
import net.mysticalcreatures.entity.mowz.MowzLook;

/**
 * O modelo GeckoLib da tribo Umvuthana. O andar não está nas animações: o original soma ondas a cada osso, um jogo delas para cada lado e
 * outro para correr ({@code gaits} no arquivo do modelo, tirado por {@code tools/PassosMowzie.js}).
 */
public final class TribeModel extends FangModel {
    public static final String NAME = "mowz_umvuthana";
    /** Uma onda por osso e por eixo: a constante e, para cada meia passada, o cosseno e o seno dela. */
    private record Wave(ModelPart part, String axis, float[] terms) {
        void add(float half, float power) {
            float sum = this.terms[0];
            for (int i = 1; i < this.terms.length; i += 2) {
                float angle = half * (i / 2 + 1);
                sum += this.terms[i] * Mth.cos(angle) + this.terms[i + 1] * Mth.sin(angle);
            }
            sum *= power;
            switch (this.axis) {
                case "x" -> this.part.xRot += sum;
                case "y" -> this.part.yRot += sum;
                case "z" -> this.part.zRot += sum;
                case "py" -> this.part.y += sum;
                case "px" -> this.part.x += sum;
                case "pz" -> this.part.z += sum;
                default -> throw new IllegalStateException(this.axis);
            }
        }
    }

    private record Gait(float speed, List<Wave> waves) {}

    /** Na ordem de {@code MowzLook.values}: frente, trás, esquerda, direita e a corrida. */
    private final Gait[] gaits;
    private final ModelPart top = this.part("root"), head = this.part("head"), neck = this.part("neck"), hips = this.part("hips"), mask = this.part("mask");

    public TribeModel() {
        super(NAME);
        JsonObject gaits = JsonModels.data(NAME).getAsJsonObject("gaits");
        this.gaits = List.of("walkForward", "walkBackward", "walkLeft", "walkRight", "run").stream().map(name -> this.gait(gaits.getAsJsonObject(name))).toArray(Gait[]::new);
    }

    private Gait gait(JsonObject data) {
        List<Wave> waves = new ArrayList<>();
        for (Map.Entry<String, JsonElement> bone : data.getAsJsonObject("bones").entrySet()) {
            for (Map.Entry<String, JsonElement> axis : bone.getValue().getAsJsonObject().entrySet()) {
                JsonArray list = axis.getValue().getAsJsonArray();
                float[] terms = new float[list.size()];
                for (int i = 0; i < terms.length; i++) terms[i] = list.get(i).getAsFloat();
                waves.add(new Wave(this.part(bone.getKey()), axis.getKey(), terms));
            }
        }
        return new Gait(data.get("speed").getAsFloat(), waves);
    }

    @Override
    protected void finish(CreatureRenderState state) {
        MowzLook look = state.mowz;
        boolean raptor = look.mask.equals("fury"), elite = raptor || look.mask.equals("faith");
        for (String bone : new String[] {"crest1", "crestLeft", "crestRight"}) if (!elite) this.hide(bone);
        this.hide(raptor ? "leftIndexClaw" : "leftIndexTalon");
        this.hide(raptor ? "rightIndexClaw" : "rightIndexTalon");
        float size = elite ? 0.93F : 0.83F;
        this.top.xScale *= size;
        this.top.yScale *= size;
        this.top.zScale *= size;
        // o corpo se encolhe para dentro da máscara, e ela não
        if (!state.actionRole.startsWith("teleport")) {
            this.mask.xScale = 1.0F / this.hips.xScale;
            this.mask.yScale = 1.0F / this.hips.yScale;
            this.mask.zScale = 1.0F / this.hips.zScale;
        }
        if (look.headLook) {
            float pitch = state.xRot * Mth.DEG_TO_RAD / 2.0F, yaw = Mth.wrapDegrees(state.yRot) * Mth.DEG_TO_RAD / 2.0F;
            this.head.xRot += pitch;
            this.head.yRot += yaw;
            this.neck.xRot += pitch;
            this.neck.yRot += yaw;
        }
        float power = Math.min(0.7F, state.walkAnimationSpeed * 2.0F) * this.control("locomotionAnimController"), run = look.values[4];
        if (power <= 0.001F) return;
        for (int i = 0; i < this.gaits.length; i++) {
            float share = i == 4 ? run : look.values[i] * (1.0F - run);
            if (share <= 0.001F) continue;
            float half = state.walkAnimationPos * 1.4F * this.gaits[i].speed * 0.5F;
            for (Wave wave : this.gaits[i].waves) wave.add(half, share * power);
        }
    }

    /** O osso que leva a máscara agora: o rosto, ou a mão que acabou de tirá-la. */
    String maskBone() {
        return this.control("maskPlacementSwitchController") >= 1.0F ? "maskHand" : "maskTwitcher";
    }
}
