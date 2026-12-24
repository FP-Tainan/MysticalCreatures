package net.mysticalcreatures.client.ice;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.mowz.MowzModel;
import net.mysticalcreatures.entity.ice.IceLook;

/**
 * As criaturas do Ice and Fire, que o original desenhava com a biblioteca Citadel. As contas de andar e balançar são as mesmas do
 * LLibrary; a mais vêm as poses do arquivo ({@code "poses"}), para onde o corpo vai aos poucos conforme cada progresso.
 */
public abstract class CitadelModel extends MowzModel {
    /** Uma peça numa pose: o giro de quando ela está completa e, se sai do lugar, a posição. */
    protected record Held(String part, float x, float y, float z, float @org.jspecify.annotations.Nullable [] at) {}

    private static final Map<String, Map<String, List<Held>>> POSES = new ConcurrentHashMap<>();
    private final Map<String, List<Held>> poses;
    private final Map<String, ModelPart> held = new HashMap<>();
    /** O que a criatura conta a mais: os progressos, a sela, o tamanho. */
    protected IceLook ice = new IceLook();

    protected CitadelModel(ModelPart root, String name) {
        super(root, name);
        this.poses = poses(name);
        this.poses.values().forEach(pose -> pose.forEach(part -> this.held.computeIfAbsent(part.part, this::part)));
    }

    static Map<String, List<Held>> poses(String model) {
        return POSES.computeIfAbsent(model, CitadelModel::read);
    }

    private static Map<String, List<Held>> read(String model) {
        Map<String, List<Held>> poses = new HashMap<>();
        JsonObject data = JsonModels.data(model);
        if (!data.has("poses")) return poses;
        data.getAsJsonObject("poses").entrySet().forEach(entry -> {
            List<Held> pose = new ArrayList<>();
            for (String line : entry.getValue().getAsString().split(";")) {
                String[] word = line.trim().split(" ");
                if (word.length < 4) continue;
                pose.add(new Held(word[0], Float.parseFloat(word[1]), Float.parseFloat(word[2]), Float.parseFloat(word[3]),
                        word.length < 7 ? null : new float[] {Float.parseFloat(word[4]), Float.parseFloat(word[5]), Float.parseFloat(word[6])}));
            }
            poses.put(entry.getKey(), pose);
        });
        return poses;
    }

    @Override
    protected final void pose(float f, float f1, float age, float yaw, float pitch) {
        this.ice = this.state.ice;
        this.move(f, f1, age, yaw, pitch);
    }

    protected abstract void move(float f, float f1, float age, float yaw, float pitch);

    protected final ModelPart held(String part) {
        return this.held.get(part);
    }

    /** Anda até a pose na medida do progresso; as que vêm uma depois da outra se somam, como no original. */
    protected final void lean(String name, float progress, float full) {
        if (progress <= 0.0F) return;
        List<Held> pose = this.poses.get(name);
        if (pose == null) throw new IllegalArgumentException("o modelo não tem a pose " + name);
        float share = progress / full;
        for (Held to : pose) {
            ModelPart part = this.held.get(to.part);
            PartPose rest = part.getInitialPose();
            part.xRot += share * (to.x - rest.xRot());
            part.yRot += share * (to.y - rest.yRot());
            part.zRot += share * (to.z - rest.zRot());
            if (to.at == null) continue;
            part.x += share * (to.at[0] - rest.x());
            part.y += share * (to.at[1] - rest.y());
            part.z += share * (to.at[2] - rest.z());
        }
    }

    /** Divide entre as peças o ângulo que sobrou da curva. */
    protected static void trail(float angle, ModelPart... parts) {
        for (ModelPart part : parts) part.yRot += angle / parts.length;
    }
}
