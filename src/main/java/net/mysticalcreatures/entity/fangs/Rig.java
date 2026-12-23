package net.mysticalcreatures.entity.fangs;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * O esqueleto de um modelo animado, posto para andar também no servidor. O verme roxo tem 12 blocos de corpo que se mexem: no
 * original, quem dizia ao servidor onde está cada pedaço era o jogo de cada jogador, pela rede; aqui o servidor lê a mesma
 * animação e faz a conta.
 */
public final class Rig {
    private record Key(float time, float x, float y, float z, boolean smooth) {}

    private record Channels(Key @Nullable [] rot, Key @Nullable [] pos, Key @Nullable [] scale) {}

    private record Anim(float length, boolean loop, Map<String, Channels> bones) {}

    private record Bone(@Nullable String parent, float[] pos, float[] rot) {}

    private final Map<String, Bone> bones = new LinkedHashMap<>();
    private final Map<String, Anim> anims = new HashMap<>();
    private final float scale;

    private Rig(JsonObject data) {
        this.scale = data.get("scale").getAsFloat();
        for (JsonElement element : data.getAsJsonArray("parts")) {
            JsonObject part = element.getAsJsonObject();
            this.bones.put(part.get("name").getAsString(), new Bone(part.has("parent") ? part.get("parent").getAsString() : null, floats(part.getAsJsonArray("pos")), floats(part.getAsJsonArray("rot"))));
        }
        for (Map.Entry<String, JsonElement> entry : data.getAsJsonObject("anims").entrySet()) {
            JsonObject anim = entry.getValue().getAsJsonObject();
            Map<String, Channels> channels = new HashMap<>();
            for (Map.Entry<String, JsonElement> bone : anim.getAsJsonObject("bones").entrySet()) {
                JsonObject c = bone.getValue().getAsJsonObject();
                channels.put(bone.getKey(), new Channels(keys(c, "rot"), keys(c, "pos"), keys(c, "scale")));
            }
            this.anims.put(entry.getKey(), new Anim(anim.get("length").getAsFloat(), anim.get("loop").getAsBoolean(), channels));
        }
    }

    public static Rig load(String model) {
        String path = "/assets/mysticalcreatures/models_entity/" + model + ".json";
        try (InputStream in = Rig.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("modelo não encontrado: " + path);
            return new Rig(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (java.io.IOException e) {
            throw new IllegalStateException(path, e);
        }
    }

    private static float[] floats(JsonArray array) {
        float[] out = new float[array.size()];
        for (int i = 0; i < out.length; i++) out[i] = array.get(i).getAsFloat();
        return out;
    }

    private static Key @Nullable [] keys(JsonObject channels, String name) {
        if (!channels.has(name)) return null;
        JsonArray array = channels.getAsJsonArray(name);
        Key[] keys = new Key[array.size()];
        for (int i = 0; i < keys.length; i++) {
            float[] k = floats(array.get(i).getAsJsonArray());
            keys[i] = new Key(k[0], k[1], k[2], k[3], k[4] == 1.0F);
        }
        return keys;
    }

    private static Vector3f sample(Key @Nullable [] keys, float time, float rest) {
        if (keys == null || keys.length == 0) return new Vector3f(rest);
        int next = 0;
        while (next < keys.length && keys[next].time <= time) next++;
        int from = Math.max(0, next - 1), to = Math.min(keys.length - 1, next);
        Key a = keys[from], b = keys[to];
        float t = to == from ? 0.0F : Math.clamp((time - a.time) / (b.time - a.time), 0.0F, 1.0F);
        if (!b.smooth) return new Vector3f(Mth.lerp(t, a.x, b.x), Mth.lerp(t, a.y, b.y), Mth.lerp(t, a.z, b.z));
        Key before = keys[Math.max(0, from - 1)], after = keys[Math.min(keys.length - 1, to + 1)];
        return new Vector3f(Mth.catmullrom(t, before.x, a.x, b.x, after.x), Mth.catmullrom(t, before.y, a.y, b.y, after.y), Mth.catmullrom(t, before.z, a.z, b.z, after.z));
    }

    /** Uma pose: a animação de fundo, a do gesto por cima dos ossos que ela mexe e o giro da cabeça. */
    public record Stance(String base, float baseSeconds, String action, float actionSeconds, Map<String, float[]> turns) {}

    /** Onde o osso está, em blocos a partir dos pés de quem olha para {@code yaw}. */
    public Vec3 locate(String bone, Stance stance, float yaw) {
        Matrix4f matrix = new Matrix4f().rotateY((180.0F - yaw) * Mth.DEG_TO_RAD).scale(-1.0F, -1.0F, 1.0F).translate(0.0F, -1.501F, 0.0F);
        if (this.scale != 1.0F) matrix.translate(0.0F, 1.501F * (1.0F - this.scale), 0.0F).scale(this.scale);
        this.apply(matrix, bone, stance);
        Vector3f at = matrix.transformPosition(new Vector3f());
        return new Vec3(at.x, at.y, at.z);
    }

    private void apply(Matrix4f matrix, String name, Stance stance) {
        Bone bone = this.bones.get(name);
        if (bone == null) return;
        if (bone.parent != null) this.apply(matrix, bone.parent, stance);
        Anim anim = this.anims.get(stance.action);
        float time = stance.actionSeconds;
        if (anim == null || !anim.bones.containsKey(name)) {
            anim = this.anims.get(stance.base);
            time = stance.baseSeconds;
        }
        Channels channels = anim == null ? null : anim.bones.get(name);
        if (anim != null) time = anim.loop ? time % anim.length : Math.min(time, anim.length);
        Vector3f rot = channels == null ? new Vector3f() : sample(channels.rot, time, 0.0F), pos = channels == null ? new Vector3f() : sample(channels.pos, time, 0.0F);
        Vector3f size = channels == null ? new Vector3f(1.0F) : sample(channels.scale, time, 1.0F);
        float[] turn = stance.turns.get(name);
        if (turn != null) rot.add(turn[0], turn[1], turn[2]);
        matrix.translate((bone.pos[0] + pos.x) / 16.0F, (bone.pos[1] - pos.y) / 16.0F, (bone.pos[2] + pos.z) / 16.0F);
        matrix.rotateZYX(bone.rot[2] + rot.z * Mth.DEG_TO_RAD, bone.rot[1] + rot.y * Mth.DEG_TO_RAD, bone.rot[0] + rot.x * Mth.DEG_TO_RAD);
        matrix.scale(size.x, size.y, size.z);
    }
}
