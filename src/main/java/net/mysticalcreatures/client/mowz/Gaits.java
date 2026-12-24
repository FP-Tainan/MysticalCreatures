package net.mysticalcreatures.client.mowz;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.JsonModels;

/**
 * O andar que não está nas animações: o original soma ondas a cada osso, um jogo delas para cada lado e outro para correr
 * ({@code gaits} no arquivo do modelo, tirado por {@code tools/PassosMowzie.js}).
 */
final class Gaits {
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

    private final Gait[] gaits;
    private final float speed;

    /** Os andares pedidos, na ordem, de um modelo; {@code speed} é o passo do original. */
    Gaits(String model, Function<String, ModelPart> bones, float speed, String... names) {
        JsonObject all = JsonModels.data(model).getAsJsonObject("gaits");
        this.speed = speed;
        this.gaits = new Gait[names.length];
        for (int i = 0; i < names.length; i++) this.gaits[i] = read(all.getAsJsonObject(names[i]), bones);
    }

    private static Gait read(JsonObject data, Function<String, ModelPart> bones) {
        List<Wave> waves = new ArrayList<>();
        for (Map.Entry<String, JsonElement> bone : data.getAsJsonObject("bones").entrySet()) {
            for (Map.Entry<String, JsonElement> axis : bone.getValue().getAsJsonObject().entrySet()) {
                JsonArray list = axis.getValue().getAsJsonArray();
                float[] terms = new float[list.size()];
                for (int i = 0; i < terms.length; i++) terms[i] = list.get(i).getAsFloat();
                waves.add(new Wave(bones.apply(bone.getKey()), axis.getKey(), terms));
            }
        }
        return new Gait(data.get("speed").getAsFloat(), waves);
    }

    /** Soma um andar à pose, com esta força. */
    void add(int gait, float walked, float power) {
        if (power <= 0.001F) return;
        float half = walked * this.speed * this.gaits[gait].speed * 0.5F;
        for (Wave wave : this.gaits[gait].waves) wave.add(half, power);
    }
}
