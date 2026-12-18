package net.mysticalcreatures.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.MeshTransformer;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * Modelos e animações descritos em JSON ({@code assets/mysticalcreatures/models_entity/<nome>.json}), já convertidos pela
 * ferramenta de porte para as coordenadas do jogo. Servem aos animais vindos de mods que usam GeckoLib.
 */
public final class JsonModels {
    private static final Map<String, JsonObject> CACHE = new ConcurrentHashMap<>();

    private JsonModels() {}

    public static ModelLayerLocation location(String name) {
        return new ModelLayerLocation(MysticalCreatures.id(name), "main");
    }

    static JsonObject data(String name) {
        return CACHE.computeIfAbsent(name, n -> {
            String path = "/assets/mysticalcreatures/models_entity/" + n + ".json";
            try (InputStream in = JsonModels.class.getResourceAsStream(path)) {
                if (in == null) throw new IllegalStateException("modelo não encontrado: " + path);
                return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new IllegalStateException(path, e);
            }
        });
    }

    public static LayerDefinition layer(String name) {
        JsonObject data = data(name);
        MeshDefinition mesh = new MeshDefinition();
        Map<String, PartDefinition> parts = new HashMap<>();
        for (JsonElement element : data.getAsJsonArray("parts")) {
            JsonObject part = element.getAsJsonObject();
            CubeListBuilder cubes = CubeListBuilder.create();
            for (JsonElement cubeElement : part.getAsJsonArray("cubes")) {
                JsonObject cube = cubeElement.getAsJsonObject();
                float[] uv = floats(cube, "uv"), from = floats(cube, "from"), size = floats(cube, "size");
                cubes.texOffs((int) uv[0], (int) uv[1]).mirror(cube.get("mirror").getAsBoolean())
                        .addBox(from[0], from[1], from[2], size[0], size[1], size[2], new CubeDeformation(cube.get("inflate").getAsFloat()));
            }
            float[] pos = floats(part, "pos"), rot = floats(part, "rot");
            PartDefinition parent = part.has("parent") ? parts.get(part.get("parent").getAsString()) : mesh.getRoot();
            String partName = part.get("name").getAsString();
            parts.put(partName, parent.addOrReplaceChild(partName, cubes, PartPose.offsetAndRotation(pos[0], pos[1], pos[2], rot[0], rot[1], rot[2])));
        }
        LayerDefinition layer = LayerDefinition.create(mesh, data.get("texW").getAsInt(), data.get("texH").getAsInt());
        float scale = data.get("scale").getAsFloat();
        return scale == 1.0F ? layer : layer.apply(MeshTransformer.scaling(scale));
    }

    static @Nullable String head(String name) {
        JsonObject data = data(name);
        return data.has("head") ? data.get("head").getAsString() : null;
    }

    /** Nome de cada parte -> nome do pai (ou "" na raiz), na ordem do arquivo. */
    static Map<String, String> partTree(String name) {
        Map<String, String> tree = new LinkedHashMap<>();
        for (JsonElement element : data(name).getAsJsonArray("parts")) {
            JsonObject part = element.getAsJsonObject();
            tree.put(part.get("name").getAsString(), part.has("parent") ? part.get("parent").getAsString() : "");
        }
        return tree;
    }

    /** Cada peça do modelo pelo nome, esteja onde estiver na hierarquia. */
    static Map<String, ModelPart> parts(ModelPart root, String name) {
        Map<String, ModelPart> byName = new LinkedHashMap<>();
        for (ModelPart part : root.getAllParts()) {
            for (String partName : partTree(name).keySet()) if (part.hasChild(partName)) byName.put(partName, part.getChild(partName));
        }
        return byName;
    }

    /** Papel ("idle", "swim", "walk", "attack"...) -> animação. */
    static Map<String, AnimationDefinition> animations(String name) {
        Map<String, AnimationDefinition> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : data(name).getAsJsonObject("anims").entrySet()) {
            JsonObject anim = entry.getValue().getAsJsonObject();
            AnimationDefinition.Builder builder = AnimationDefinition.Builder.withLength(anim.get("length").getAsFloat());
            if (anim.get("loop").getAsBoolean()) builder.looping();
            for (Map.Entry<String, JsonElement> bone : anim.getAsJsonObject("bones").entrySet()) {
                JsonObject channels = bone.getValue().getAsJsonObject();
                channel(builder, bone.getKey(), channels, "rot", AnimationChannel.Targets.ROTATION);
                channel(builder, bone.getKey(), channels, "pos", AnimationChannel.Targets.POSITION);
                channel(builder, bone.getKey(), channels, "scale", AnimationChannel.Targets.SCALE);
            }
            result.put(entry.getKey(), builder.build());
        }
        return result;
    }

    static float animationLength(String name, String role) {
        JsonObject anims = data(name).getAsJsonObject("anims");
        return anims.has(role) ? anims.getAsJsonObject(role).get("length").getAsFloat() : 0.0F;
    }

    private static void channel(AnimationDefinition.Builder builder, String bone, JsonObject channels, String key, AnimationChannel.Target target) {
        if (!channels.has(key)) return;
        List<Keyframe> frames = new ArrayList<>();
        for (JsonElement element : channels.getAsJsonArray(key)) {
            JsonArray k = element.getAsJsonArray();
            float x = k.get(1).getAsFloat(), y = k.get(2).getAsFloat(), z = k.get(3).getAsFloat();
            frames.add(new Keyframe(k.get(0).getAsFloat(),
                    switch (key) {
                        case "rot" -> KeyframeAnimations.degreeVec(x, y, z);
                        case "pos" -> KeyframeAnimations.posVec(x, y, z);
                        default -> KeyframeAnimations.scaleVec(x, y, z);
                    },
                    k.get(4).getAsInt() == 1 ? AnimationChannel.Interpolations.CATMULLROM : AnimationChannel.Interpolations.LINEAR));
        }
        builder.addAnimation(bone, new AnimationChannel(target, frames.toArray(Keyframe[]::new)));
    }

    private static float[] floats(JsonObject object, String key) {
        JsonArray array = object.getAsJsonArray(key);
        float[] result = new float[array.size()];
        for (int i = 0; i < result.length; i++) result[i] = array.get(i).getAsFloat();
        return result;
    }
}
