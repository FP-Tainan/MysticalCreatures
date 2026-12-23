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

    public static JsonObject data(String name) {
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

    /** Algum cubo tem UV por face, que a camada do jogo não sabe guardar. */
    static boolean hasFaces(String name) {
        for (JsonElement part : data(name).getAsJsonArray("parts")) {
            for (JsonElement cube : part.getAsJsonObject().getAsJsonArray("cubes")) if (cube.getAsJsonObject().has("faces")) return true;
        }
        return false;
    }

    /**
     * Monta o modelo direto em peças (sem camada registrada), respeitando a UV por face dos cubos que a têm ("faces"):
     * só as faces descritas aparecem, cada uma com a sua região da textura. Serve às armaduras GeckoLib e a todo bicho cujo
     * modelo tem cubos assim (os orcs, quase todos os goblins, os do Fangs n' Claws).
     */
    public static ModelPart bake(String name) {
        JsonObject data = data(name);
        int texW = data.get("texW").getAsInt(), texH = data.get("texH").getAsInt();
        Map<String, List<ModelPart.Cube>> cubes = new LinkedHashMap<>();
        Map<String, PartPose> poses = new HashMap<>();
        Map<String, List<String>> children = new LinkedHashMap<>();
        List<String> roots = new ArrayList<>();
        for (JsonElement element : data.getAsJsonArray("parts")) {
            JsonObject part = element.getAsJsonObject();
            String partName = part.get("name").getAsString();
            List<ModelPart.Cube> list = new ArrayList<>();
            for (JsonElement cubeElement : part.getAsJsonArray("cubes")) list.add(cube(cubeElement.getAsJsonObject(), texW, texH));
            float[] pos = floats(part, "pos"), rot = floats(part, "rot");
            cubes.put(partName, list);
            poses.put(partName, PartPose.offsetAndRotation(pos[0], pos[1], pos[2], rot[0], rot[1], rot[2]));
            children.put(partName, new ArrayList<>());
            if (part.has("parent")) children.get(part.get("parent").getAsString()).add(partName);
            else roots.add(partName);
        }
        Map<String, ModelPart> top = new LinkedHashMap<>();
        for (String root : roots) top.put(root, part(root, cubes, poses, children));
        ModelPart whole = new ModelPart(List.of(), top);
        // o tamanho, como o MeshTransformer.scaling da camada: a partir dos pés
        float scale = data.get("scale").getAsFloat();
        if (scale != 1.0F) {
            PartPose pose = PartPose.ZERO.scaled(scale).translated(0.0F, 24.016F * (1.0F - scale), 0.0F);
            whole.setInitialPose(pose);
            whole.loadPose(pose);
        }
        return whole;
    }

    private static ModelPart part(String name, Map<String, List<ModelPart.Cube>> cubes, Map<String, PartPose> poses, Map<String, List<String>> children) {
        Map<String, ModelPart> baked = new LinkedHashMap<>();
        for (String child : children.get(name)) baked.put(child, part(child, cubes, poses, children));
        ModelPart part = new ModelPart(cubes.get(name), baked);
        part.setInitialPose(poses.get(name));
        part.loadPose(poses.get(name));
        return part;
    }

    /** As faces do Bedrock nas do jogo (o eixo X vira, e o "up" do Bedrock é a face de y mínimo, que o jogo chama de DOWN). */
    private static net.minecraft.core.Direction side(String face) {
        return switch (face) {
            case "north" -> net.minecraft.core.Direction.NORTH;
            case "south" -> net.minecraft.core.Direction.SOUTH;
            case "east" -> net.minecraft.core.Direction.WEST;
            case "west" -> net.minecraft.core.Direction.EAST;
            case "up" -> net.minecraft.core.Direction.DOWN;
            default -> net.minecraft.core.Direction.UP;
        };
    }

    private static ModelPart.Cube cube(JsonObject cube, int texW, int texH) {
        float[] uv = floats(cube, "uv"), from = floats(cube, "from"), size = floats(cube, "size");
        float grow = cube.get("inflate").getAsFloat();
        boolean mirror = cube.get("mirror").getAsBoolean();
        JsonObject faces = cube.has("faces") ? cube.getAsJsonObject("faces") : null;
        java.util.Set<net.minecraft.core.Direction> sides = java.util.EnumSet.allOf(net.minecraft.core.Direction.class);
        Map<net.minecraft.core.Direction, float[]> regions = new java.util.EnumMap<>(net.minecraft.core.Direction.class);
        if (faces != null) {
            sides = java.util.EnumSet.noneOf(net.minecraft.core.Direction.class);
            for (Map.Entry<String, JsonElement> face : faces.entrySet()) {
                JsonArray r = face.getValue().getAsJsonArray();
                net.minecraft.core.Direction side = side(face.getKey());
                sides.add(side);
                regions.put(side, new float[] {r.get(0).getAsFloat(), r.get(1).getAsFloat(), r.get(2).getAsFloat(), r.get(3).getAsFloat()});
            }
        }
        ModelPart.Cube baked = new ModelPart.Cube((int) uv[0], (int) uv[1], from[0], from[1], from[2], size[0], size[1], size[2], grow, grow, grow, mirror, texW, texH, sides);
        if (faces == null || mirror) return baked;
        // a ordem das faces no cubo do jogo; cada uma ganha a sua região (u, v, largura, altura; negativa = espelhada)
        net.minecraft.core.Direction[] order = {net.minecraft.core.Direction.DOWN, net.minecraft.core.Direction.UP, net.minecraft.core.Direction.WEST,
                net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH};
        int index = 0;
        for (net.minecraft.core.Direction side : order) {
            if (!sides.contains(side)) continue;
            float[] r = regions.get(side);
            ModelPart.Polygon old = baked.polygons[index];
            baked.polygons[index++] = new ModelPart.Polygon(old.vertices().clone(), r[0], r[1], r[0] + r[2], r[1] + r[3], texW, texH, false, side);
        }
        return baked;
    }

    static @Nullable String head(String name) {
        JsonObject data = data(name);
        return data.has("head") ? data.get("head").getAsString() : null;
    }

    /** Nome de cada parte -> nome do pai (ou "" na raiz), na ordem do arquivo. */
    public static Map<String, String> partTree(String name) {
        Map<String, String> tree = new LinkedHashMap<>();
        for (JsonElement element : data(name).getAsJsonArray("parts")) {
            JsonObject part = element.getAsJsonObject();
            tree.put(part.get("name").getAsString(), part.has("parent") ? part.get("parent").getAsString() : "");
        }
        return tree;
    }

    /** Cada peça do modelo pelo nome, esteja onde estiver na hierarquia. */
    public static Map<String, ModelPart> parts(ModelPart root, String name) {
        Map<String, ModelPart> byName = new LinkedHashMap<>();
        for (ModelPart part : root.getAllParts()) {
            for (String partName : partTree(name).keySet()) if (part.hasChild(partName)) byName.put(partName, part.getChild(partName));
        }
        return byName;
    }

    /** Papel ("idle", "swim", "walk", "attack"...) -> animação. */
    public static Map<String, AnimationDefinition> animations(String name) {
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

    /**
     * O passo dos modelos que andam pela distância e não pelo tempo ({@code "stride"}, o fator do animateWalk do jogo);
     * 0 = a animação de andar toca pelo relógio.
     */
    static float stride(String name) {
        JsonObject data = data(name);
        return data.has("stride") ? data.get("stride").getAsFloat() : 0.0F;
    }

    /** As ações que se somam à pose de andar ou parado, sem tomar o corpo todo ({@code "overlay"}). */
    static java.util.Set<String> overlays(String name) {
        java.util.Set<String> roles = new java.util.HashSet<>();
        JsonObject data = data(name);
        if (data.has("overlay")) for (JsonElement role : data.getAsJsonArray("overlay")) roles.add(role.getAsString());
        return roles;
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
