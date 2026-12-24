import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import javax.imageio.ImageIO;

/**
 * Ferramentas do porte que antes saíam do tools/port.js (que precisa de Node), refeitas em Java para rodar só com o JDK.
 * Dão o mesmo resultado que o geo.js e o gerador de ovos do port.js.
 *
 * <pre>
 * java -cp &lt;gson.jar&gt; tools/Porte.java modelo &lt;geo.json&gt; &lt;animation.json ou -&gt; &lt;saída.json&gt; [escala] [papel=animação ...]
 *
 * Num papel, {@code a+b} junta duas animações que tocam ao mesmo tempo em ossos diferentes (o corpo e os braços do
 * fantasma, que o original toca em dois controladores). {@code sem=a+b} tira os cubos dessas partes (o fantasminha sem a
 * planta na cabeça), deixando as partes para as animações.
 * java -cp &lt;gson.jar&gt; tools/Porte.java ovo &lt;textura.png&gt; &lt;saída.png&gt;
 * java -cp &lt;gson.jar&gt; tools/Porte.java quadro &lt;textura animada.png&gt; &lt;saída.png&gt;   (só o primeiro quadro)
 * </pre>
 */
public class Porte {
    public static void main(String[] args) throws IOException {
        switch (args.length == 0 ? "" : args[0]) {
            case "modelo" -> modelo(args);
            case "ovo" -> ovo(new File(args[1]), new File(args[2]));
            case "quadro" -> quadro(new File(args[1]), new File(args[2]));
            default -> {
                System.err.println("uso: modelo | ovo | quadro (ver o começo do arquivo)");
                System.exit(1);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ modelo

    /** Papéis de animação e os nomes que cada mod costuma dar a eles (o primeiro que existir vale), como no port.js. */
    private static final Map<String, List<String>> ROLES = new LinkedHashMap<>();

    static {
        ROLES.put("idle", List.of("idle", "idle1", "ghost_idle", "neutral"));
        ROLES.put("walk", List.of("walk", "walking", "move", "ghost_move"));
        ROLES.put("run", List.of("run", "running", "sprint", "chase"));
        ROLES.put("attack", List.of("attack", "attack1", "melee", "bite", "bonk"));
        ROLES.put("swim", List.of("swim"));
        ROLES.put("fly", List.of("fly", "flying"));
        ROLES.put("sleep", List.of("sleep"));
    }

    private static void modelo(String[] args) throws IOException {
        double scale = args.length > 4 && !args[4].contains("=") ? Double.parseDouble(args[4]) : 1.0;
        Map<String, List<String>> roles = new LinkedHashMap<>(ROLES);
        List<String> without = new ArrayList<>();
        for (int i = 4; i < args.length; i++) {
            if (!args[i].contains("=")) continue;
            String[] kv = args[i].split("=", 2);
            if (kv[0].equals("sem")) {
                without.addAll(List.of(kv[1].split("\\+")));
                continue;
            }
            roles.put(kv[0], List.of(kv[1].split(",")));
        }
        JsonObject model = convertGeo(Path.of(args[1]), scale);
        for (var part : model.getAsJsonArray("parts")) {
            if (without.contains(part.getAsJsonObject().get("name").getAsString())) part.getAsJsonObject().add("cubes", new com.google.gson.JsonArray());
        }
        if (!args[2].equals("-") && Files.exists(Path.of(args[2]))) {
            JsonObject animations = read(Path.of(args[2])).getAsJsonObject("animations");
            List<String> names = new ArrayList<>();
            if (animations != null) for (String name : animations.keySet()) names.add(shortName(name));
            for (Map.Entry<String, List<String>> role : roles.entrySet()) {
                String found = null;
                for (String option : role.getValue()) {
                    if (option.contains("+")) {
                        boolean all = true;
                        for (String piece : option.split("\\+")) all &= names.contains(piece);
                        if (all) found = option;
                    }
                    for (String n : names) if (found == null && n.toLowerCase().equals(option)) found = n;
                    if (found != null) break;
                }
                if (found != null) convertAnim(animations, model, role.getKey(), found);
            }
        }
        model.remove("bbox");
        Files.writeString(Path.of(args[3]), json(model, "") + "\n", StandardCharsets.UTF_8);
    }

    private static String shortName(String name) {
        return name.substring(name.lastIndexOf('.') + 1);
    }

    private static JsonObject convertGeo(Path file, double scale) throws IOException {
        JsonObject g = read(file).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        Map<String, JsonObject> bones = new LinkedHashMap<>();
        for (JsonElement b : g.getAsJsonArray("bones")) bones.put(b.getAsJsonObject().get("name").getAsString(), b.getAsJsonObject());
        JsonArray parts = new JsonArray();
        Set<String> done = new HashSet<>();
        double[] min = {1e9, 1e9, 1e9}, max = {-1e9, -1e9, -1e9};
        for (JsonObject b : bones.values()) add(b, bones, parts, done, min, max);
        JsonObject description = g.getAsJsonObject("description");
        JsonObject out = new JsonObject();
        out.addProperty("texW", description.get("texture_width").getAsNumber());
        out.addProperty("texH", description.get("texture_height").getAsNumber());
        out.addProperty("scale", scale);
        out.add("parts", parts);
        out.add("anims", new JsonObject());
        for (String name : bones.keySet()) {
            if (name.equalsIgnoreCase("head")) {
                out.addProperty("head", name);
                break;
            }
        }
        JsonArray bbox = new JsonArray();
        for (int k = 0; k < 3; k++) bbox.add(fixed((max[k] - min[k]) / 16 * scale, 2));
        out.add("bbox", bbox);
        return out;
    }

    private static void add(JsonObject b, Map<String, JsonObject> bones, JsonArray parts, Set<String> done, double[] min, double[] max) {
        String name = b.get("name").getAsString();
        if (done.contains(name)) return;
        String parentName = b.has("parent") ? b.get("parent").getAsString() : null;
        JsonObject parentBone = parentName != null ? bones.get(parentName) : null;
        if (parentBone != null) add(parentBone, bones, parts, done, min, max);
        done.add(name);
        double[] p = vec(b.get("pivot"));
        JsonObject part = new JsonObject();
        part.addProperty("name", name);
        if (parentBone != null) {
            double[] q = vec(parentBone.get("pivot"));
            part.add("pos", array(p[0] - q[0], q[1] - p[1], p[2] - q[2]));
        } else {
            part.add("pos", array(p[0], 24 - p[1], p[2]));
        }
        part.add("rot", rad(b.get("rotation")));
        JsonArray cubes = new JsonArray();
        part.add("cubes", cubes);
        if (parentBone != null) part.addProperty("parent", parentName);
        parts.add(part);
        JsonArray list = b.getAsJsonArray("cubes");
        if (list == null) return;
        for (int i = 0; i < list.size(); i++) {
            JsonObject c = list.get(i).getAsJsonObject();
            // para quem só entende UV de caixa, o canto da face norte; o jogo usa "faces", logo abaixo
            JsonArray uv = new JsonArray();
            JsonElement rawUv = c.get("uv");
            JsonElement uvs = null;
            if (rawUv != null && rawUv.isJsonArray()) uvs = rawUv;
            else if (rawUv != null && rawUv.isJsonObject() && rawUv.getAsJsonObject().has("north")) uvs = rawUv.getAsJsonObject().getAsJsonObject("north").get("uv");
            if (uvs == null || !uvs.isJsonArray()) {
                uv.add(0);
                uv.add(0);
            } else {
                for (JsonElement x : uvs.getAsJsonArray()) uv.add(number(Math.round(toNumber(x, 0))));
            }
            double inflate = c.has("inflate") ? c.get("inflate").getAsDouble() : b.has("inflate") ? b.get("inflate").getAsDouble() : 0;
            boolean mirror = c.has("mirror") ? c.get("mirror").getAsBoolean() : b.has("mirror") && b.get("mirror").getAsBoolean();
            double[] o = vec(c.get("origin")), s = vec(c.get("size"));
            for (int k = 0; k < 3; k++) {
                min[k] = Math.min(min[k], o[k]);
                max[k] = Math.max(max[k], o[k] + s[k]);
            }
            double[] r = vec(c.get("rotation"));
            boolean rotated = c.has("rotation") && (r[0] != 0 || r[1] != 0 || r[2] != 0);
            double[] at = rotated ? vec(c.get("pivot")) : p;
            JsonObject cube = new JsonObject();
            cube.add("uv", uv);
            cube.addProperty("inflate", number(inflate));
            cube.addProperty("mirror", mirror);
            // a UV por face ("faces": face -> [u, v, largura, altura]), com que o JsonModels.bake refaz as faces do cubo
            if (rawUv != null && rawUv.isJsonObject()) {
                JsonObject faces = new JsonObject();
                for (Map.Entry<String, JsonElement> face : rawUv.getAsJsonObject().entrySet()) {
                    JsonObject f = face.getValue().getAsJsonObject();
                    double[] at0 = vec(f.get("uv")), size0 = vec(f.get("uv_size"));
                    if (f.has("uv_rotation") && f.get("uv_rotation").getAsInt() == 180) {
                        for (int k = 0; k < 2; k++) {
                            at0[k] += size0[k];
                            size0[k] = -size0[k];
                        }
                    }
                    faces.add(face.getKey(), array(at0[0], at0[1], size0[0], size0[1]));
                }
                cube.add("faces", faces);
            }
            cube.add("from", array(o[0] - at[0], at[1] - (o[1] + s[1]), o[2] - at[2]));
            cube.add("size", array(s[0], s[1], s[2]));
            if (rotated) {
                JsonObject sub = new JsonObject();
                sub.addProperty("name", name + "__c" + i);
                sub.addProperty("parent", name);
                sub.add("pos", array(at[0] - p[0], p[1] - at[1], at[2] - p[2]));
                sub.add("rot", rad(c.get("rotation")));
                JsonArray one = new JsonArray();
                one.add(cube);
                sub.add("cubes", one);
                parts.add(sub);
            } else {
                cubes.add(cube);
            }
        }
    }

    /**
     * Rotação do Bedrock para a do jogo: a mesma, nos três eixos. O arquivo guarda o X trocado (o GeckoLib o inverte ao ler, e as
     * rotações em X e Y com ele) e o jogo desenha o modelo virado 180 graus em torno de Z; as duas coisas juntas só viram o Y.
     * Até a fatia 15 o X saía invertido, e os modelos do GeckoLib apareciam espelhados.
     */
    private static JsonArray rad(JsonElement rotation) {
        double[] d = vec(rotation);
        return array(fixed(d[0] * Math.PI / 180, 5), fixed(d[1] * Math.PI / 180, 5), fixed(d[2] * Math.PI / 180, 5));
    }

    private static void convertAnim(JsonObject all, JsonObject model, String role, String shortName) {
        if (shortName.contains("+")) {
            JsonObject merged = null;
            for (String piece : shortName.split("\\+")) {
                convertAnim(all, model, role, piece);
                JsonObject anim = model.getAsJsonObject("anims").getAsJsonObject(role);
                if (anim == null) continue;
                if (merged == null) {
                    merged = anim;
                    continue;
                }
                for (Map.Entry<String, JsonElement> bone : anim.getAsJsonObject("bones").entrySet()) {
                    if (!merged.getAsJsonObject("bones").has(bone.getKey())) merged.getAsJsonObject("bones").add(bone.getKey(), bone.getValue());
                }
                if (anim.get("length").getAsDouble() > merged.get("length").getAsDouble()) merged.add("length", anim.get("length"));
            }
            if (merged != null) model.getAsJsonObject("anims").add(role, merged);
            return;
        }
        JsonObject a = null;
        for (Map.Entry<String, JsonElement> e : all.entrySet()) if (shortName(e.getKey()).equals(shortName)) a = e.getValue().getAsJsonObject();
        if (a == null) return;
        Set<String> partNames = new HashSet<>();
        for (JsonElement p : model.getAsJsonArray("parts")) partNames.add(p.getAsJsonObject().get("name").getAsString());
        double length = a.has("animation_length") ? toNumber(a.get("animation_length"), 0) : 0;
        JsonObject bones = new JsonObject();
        JsonObject source = a.getAsJsonObject("bones");
        if (length == 0 && source != null) length = period(source.toString());
        if (source != null) {
            for (Map.Entry<String, JsonElement> bone : source.entrySet()) {
                if (!partNames.contains(bone.getKey())) continue;
                JsonObject ch = bone.getValue().getAsJsonObject(), o = new JsonObject();
                if (ch.has("rotation")) o.add("rot", channel(ch.get("rotation"), length, v -> v));
                if (ch.has("position")) o.add("pos", channel(ch.get("position"), length, v -> v));
                if (ch.has("scale")) o.add("scale", channel(ch.get("scale"), length, v -> v));
                for (Map.Entry<String, JsonElement> list : o.entrySet()) {
                    for (JsonElement f : list.getValue().getAsJsonArray()) length = Math.max(length, f.getAsJsonArray().get(0).getAsDouble());
                }
                bones.add(bone.getKey(), o);
            }
        }
        JsonObject anim = new JsonObject();
        anim.addProperty("length", number(fixed(length != 0 ? length : 1, 4)));
        boolean loop = a.has("loop") && a.get("loop").isJsonPrimitive() && a.get("loop").getAsJsonPrimitive().isBoolean() && a.get("loop").getAsBoolean();
        anim.addProperty("loop", loop || List.of("idle", "swim", "walk", "run", "fly").contains(role));
        anim.add("bones", bones);
        model.getAsJsonObject("anims").add(role, anim);
    }

    private static final List<String> EASINGS = List.of("sine", "quad", "cubic", "quart", "quint", "expo", "circ", "back", "elastic");

    /** A curva do GeckoLib em número (ver Easing no mod): 0 reta, 1 catmull-rom, 2 + família * 3 + (entrando, saindo, as duas). */
    private static int easing(String name) {
        String n = name.toLowerCase();
        if (n.equals("step")) return 100;
        int way = n.startsWith("easeinout") ? 2 : n.startsWith("easein") ? 0 : n.startsWith("easeout") ? 1 : -1;
        int family = way < 0 ? -1 : EASINGS.indexOf(n.substring(way == 2 ? 9 : way == 1 ? 7 : 6));
        if (family < 0 && !n.equals("linear")) System.err.println("curva desconhecida: " + name);
        return family < 0 ? 0 : 2 + family * 3 + way;
    }

    private static final java.util.regex.Pattern RATE = java.util.regex.Pattern.compile("anim_time\\s*\\)?\\s*\\*\\s*(\\d+(?:\\.\\d+)?)");

    /** Sem duração, só com fórmulas: o tempo em que todas as ondas voltam juntas ao começo, para o laço não dar tranco. 0 = não há. */
    private static double period(String bones) {
        long common = 0;
        for (java.util.regex.Matcher rate = RATE.matcher(bones); rate.find(); ) {
            // de 50 em 50 graus por segundo: as ondas quebradas não voltam juntas, e {@link #channel} fecha a diferença
            long degrees = Math.max(50, Math.round(Double.parseDouble(rate.group(1)) / 50.0) * 50);
            while (degrees != 0) {
                long rest = common % degrees;
                common = degrees;
                degrees = rest;
            }
        }
        return common == 0 ? 0 : 360.0 / common;
    }

    /** Canal de animação: [[t, x, y, z, curva, força da curva], ...]; a curva vale do quadro de antes até este. */
    private static JsonArray channel(JsonElement value, double length, UnaryOperator<double[]> map) {
        List<double[]> frames = new ArrayList<>();
        if (value.isJsonObject()) {
            JsonObject keys = value.getAsJsonObject();
            List<Map.Entry<Double, JsonElement>> sorted = new ArrayList<>();
            for (Map.Entry<String, JsonElement> e : keys.entrySet()) {
                Double t = parse(e.getKey());
                if (t != null) sorted.add(Map.entry(t, e.getValue()));
            }
            sorted.sort(Map.Entry.comparingByKey());
            if (sorted.isEmpty() && keys.has("vector")) return channel(keys.get("vector"), length, map);
            JsonElement before = null;
            double last = 0;
            for (Map.Entry<Double, JsonElement> key : sorted) {
                double t = key.getKey(), arg = 1;
                JsonElement raw = key.getValue(), v = raw;
                int smooth = 0;
                if (raw.isJsonObject()) {
                    JsonObject r = raw.getAsJsonObject();
                    v = r.has("post") ? r.get("post") : r.has("vector") ? r.get("vector") : r.get("pre");
                    if (r.has("lerp_mode") && r.get("lerp_mode").getAsString().equals("catmullrom")) smooth = 1;
                    if (r.has("easing")) smooth = easing(r.get("easing").getAsString());
                    if (r.has("easingArgs") && !r.getAsJsonArray("easingArgs").isEmpty()) arg = r.getAsJsonArray("easingArgs").get(0).getAsDouble();
                }
                if (v != null && v.isJsonObject() && v.getAsJsonObject().has("vector")) v = v.getAsJsonObject().get("vector");
                // entre dois quadros com expressão, o valor treme: amostra a 20 por segundo
                if (before != null && v != null && (isExpression(before) || isExpression(v))) {
                    long steps = Math.round((t - last) * 20);
                    for (int i = 1; i < steps; i++) {
                        double at = last + (t - last) * i / steps, k = (double) i / steps;
                        double[] a = map.apply(vector(before, at)), b = map.apply(vector(v, at));
                        frames.add(new double[] {fixed(at, 4), a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k, 0});
                    }
                    smooth = 0;
                }
                before = v;
                last = t;
                double[] m = map.apply(vector(v, t));
                frames.add(smooth > 1 && arg != 1 ? new double[] {fixed(t, 4), m[0], m[1], m[2], smooth, arg} : new double[] {fixed(t, 4), m[0], m[1], m[2], smooth});
            }
        } else if (isExpression(value)) {
            // expressão contínua: amostra a 20 quadros por segundo
            double end = length > 0 ? length : 2;
            long steps = Math.max(2, Math.round(end * 20));
            for (int i = 0; i <= steps; i++) {
                double t = end * i / steps;
                double[] m = map.apply(vector(value, t));
                frames.add(new double[] {fixed(t, 4), m[0], m[1], m[2], 0});
            }
            // o fim do laço encosta no começo, aos poucos (menos no que gira sem parar)
            double[] first = frames.getFirst().clone(), last = frames.getLast().clone();
            for (int axis = 1; axis <= 3; axis++) {
                double gap = first[axis] - last[axis];
                if (Math.abs(gap) < 90) for (double[] frame : frames) frame[axis] += gap * frame[0] / end;
            }
        } else {
            double[] m = map.apply(vector(value, 0));
            frames.add(new double[] {0, m[0], m[1], m[2], 0});
        }
        JsonArray out = new JsonArray();
        for (double[] f : frames) {
            JsonArray row = new JsonArray();
            for (double x : f) row.add(number(fixed(x, 4)));
            out.add(row);
        }
        return out;
    }

    private static double[] vector(JsonElement v, double t) {
        if (v == null || v.isJsonNull()) return new double[] {0, 0, 0};
        if (v.isJsonArray()) {
            JsonArray a = v.getAsJsonArray();
            double[] out = new double[3];
            for (int i = 0; i < 3; i++) out[i] = i < a.size() ? molang(a.get(i), t) : 0;
            return out;
        }
        double x = molang(v, t);
        return new double[] {x, x, x};
    }

    private static boolean isExpression(JsonElement v) {
        if (v.isJsonArray()) {
            for (JsonElement x : v.getAsJsonArray()) if (number(x) == null) return true;
            return false;
        }
        return number(v) == null;
    }

    /** O número, se o valor for um (ou um texto que é um número); senão null. */
    private static Double number(JsonElement v) {
        if (v == null || !v.isJsonPrimitive()) return null;
        if (v.getAsJsonPrimitive().isNumber()) return v.getAsDouble();
        if (v.getAsJsonPrimitive().isString()) return parse(v.getAsString());
        return null;
    }

    private static Double parse(String s) {
        String t = s.trim();
        if (t.isEmpty()) return null;
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double toNumber(JsonElement v, double otherwise) {
        Double n = number(v);
        return n == null ? otherwise : n;
    }

    /** Expressão Molang no instante t (segundos); o que não der para avaliar vira 0. */
    private static double molang(JsonElement expr, double t) {
        Double n = number(expr);
        if (n != null) return n;
        if (expr == null || !expr.isJsonPrimitive() || !expr.getAsJsonPrimitive().isString()) return 0;
        try {
            double v = new Molang(expr.getAsString().toLowerCase(), t).run();
            return Double.isFinite(v) ? v : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** Avaliador pequeno de Molang: números, + - * / %, comparações, && || ?:, math.* e query.anim_time. */
    private static final class Molang {
        private final String s;
        private final double t;
        private int i;

        Molang(String s, double t) {
            this.s = s;
            this.t = t;
        }

        double run() {
            double v = ternary();
            skip();
            if (this.i < this.s.length() && this.s.charAt(this.i) == ';') this.i++;
            skip();
            if (this.i != this.s.length()) throw new IllegalStateException("sobrou: " + this.s.substring(this.i));
            return v;
        }

        private void skip() {
            while (this.i < this.s.length() && Character.isWhitespace(this.s.charAt(this.i))) this.i++;
        }

        private boolean eat(String op) {
            skip();
            if (this.s.startsWith(op, this.i)) {
                this.i += op.length();
                return true;
            }
            return false;
        }

        private double ternary() {
            double c = or();
            if (eat("?")) {
                double a = ternary();
                if (!eat(":")) throw new IllegalStateException("falta :");
                double b = ternary();
                return c != 0 ? a : b;
            }
            return c;
        }

        private double or() {
            double v = and();
            while (eat("||")) v = (v != 0 | and() != 0) ? 1 : 0;
            return v;
        }

        private double and() {
            double v = compare();
            while (eat("&&")) v = (v != 0 & compare() != 0) ? 1 : 0;
            return v;
        }

        private double compare() {
            double v = sum();
            while (true) {
                if (eat("<=")) v = v <= sum() ? 1 : 0;
                else if (eat(">=")) v = v >= sum() ? 1 : 0;
                else if (eat("==")) v = v == sum() ? 1 : 0;
                else if (eat("!=")) v = v != sum() ? 1 : 0;
                else if (eat("<")) v = v < sum() ? 1 : 0;
                else if (eat(">")) v = v > sum() ? 1 : 0;
                else return v;
            }
        }

        private double sum() {
            double v = product();
            while (true) {
                if (eat("+")) v += product();
                else if (eat("-")) v -= product();
                else return v;
            }
        }

        private double product() {
            double v = unary();
            while (true) {
                if (eat("*")) v *= unary();
                else if (eat("/")) v /= unary();
                else if (eat("%")) v %= unary();
                else return v;
            }
        }

        private double unary() {
            if (eat("-")) return -unary();
            if (eat("+")) return unary();
            if (eat("!")) return unary() == 0 ? 1 : 0;
            return atom();
        }

        private double atom() {
            skip();
            if (eat("(")) {
                double v = ternary();
                if (!eat(")")) throw new IllegalStateException("falta )");
                return v;
            }
            int start = this.i;
            char c = this.i < this.s.length() ? this.s.charAt(this.i) : 0;
            if (Character.isDigit(c) || c == '.') {
                while (this.i < this.s.length() && (Character.isDigit(this.s.charAt(this.i)) || this.s.charAt(this.i) == '.')) this.i++;
                return Double.parseDouble(this.s.substring(start, this.i));
            }
            while (this.i < this.s.length() && (Character.isLetterOrDigit(this.s.charAt(this.i)) || this.s.charAt(this.i) == '_' || this.s.charAt(this.i) == '.')) this.i++;
            String name = this.s.substring(start, this.i);
            if (name.isEmpty()) throw new IllegalStateException("esperava um valor em " + this.i);
            if (name.startsWith("math.")) {
                String fn = name.substring(5);
                if (fn.equals("pi")) return Math.PI;
                List<Double> a = new ArrayList<>();
                if (eat("(")) {
                    if (!eat(")")) {
                        do a.add(ternary()); while (eat(","));
                        if (!eat(")")) throw new IllegalStateException("falta )");
                    }
                }
                double deg = Math.PI / 180;
                return switch (fn) {
                    case "sin" -> Math.sin(a.get(0) * deg);
                    case "cos" -> Math.cos(a.get(0) * deg);
                    case "abs" -> Math.abs(a.get(0));
                    case "pow" -> Math.pow(a.get(0), a.get(1));
                    case "sqrt" -> Math.sqrt(a.get(0));
                    case "floor" -> Math.floor(a.get(0));
                    case "ceil" -> Math.ceil(a.get(0));
                    case "round" -> (double) Math.round(a.get(0));
                    case "min" -> Math.min(a.get(0), a.get(1));
                    case "max" -> Math.max(a.get(0), a.get(1));
                    case "exp" -> Math.exp(a.get(0));
                    case "mod" -> a.get(0) % a.get(1);
                    case "clamp" -> Math.min(Math.max(a.get(0), a.get(1)), a.get(2));
                    case "lerp" -> a.get(0) + (a.get(1) - a.get(0)) * a.get(2);
                    default -> throw new IllegalStateException("função " + fn);
                };
            }
            if (name.equals("query.anim_time") || name.equals("q.anim_time") || name.equals("query.life_time") || name.equals("q.life_time")) return this.t;
            if (name.matches("(query|q|variable|v|temp|context|c)\\..+")) return 0;
            throw new IllegalStateException("nome " + name);
        }
    }

    // ------------------------------------------------------------------------------------------------ ovo

    private static final int[][] EGG_ROWS = {{1, 6, 9}, {2, 5, 10}, {3, 4, 11}, {4, 4, 11}, {5, 3, 12}, {6, 3, 12}, {7, 2, 13}, {8, 2, 13}, {9, 2, 13}, {10, 2, 13}, {11, 3, 12}, {12, 3, 12}, {13, 4, 11}, {14, 6, 9}};
    private static final int[][] SPOTS = {{6, 3}, {9, 5}, {5, 7}, {10, 8}, {7, 9}, {4, 10}, {8, 11}, {11, 11}, {6, 12}, {8, 6}};

    /** Ovo de invocação: formato de ovo na cor mais comum da textura, com pintas na segunda cor. */
    private static void ovo(File texture, File out) throws IOException {
        int[][] colors = {{120, 120, 120}, {60, 60, 60}};
        BufferedImage img = ImageIO.read(texture);
        Map<String, long[]> buckets = new LinkedHashMap<>();
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y), a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
                if (a < 200) continue;
                long[] bucket = buckets.computeIfAbsent((r >> 5) + "," + (g >> 5) + "," + (b >> 5), k -> new long[4]);
                bucket[0]++;
                bucket[1] += r;
                bucket[2] += g;
                bucket[3] += b;
            }
        }
        List<long[]> sorted = new ArrayList<>(buckets.values());
        sorted.sort((p, q) -> Long.compare(q[0], p[0]));
        if (!sorted.isEmpty()) {
            List<int[]> avg = new ArrayList<>();
            for (long[] bucket : sorted) avg.add(new int[] {(int) Math.round((double) bucket[1] / bucket[0]), (int) Math.round((double) bucket[2] / bucket[0]), (int) Math.round((double) bucket[3] / bucket[0])});
            int[] first = avg.get(0), second = null;
            for (int[] c : avg) {
                if (Math.abs(c[0] - first[0]) + Math.abs(c[1] - first[1]) + Math.abs(c[2] - first[2]) > 90) {
                    second = c;
                    break;
                }
            }
            if (second == null) second = new int[] {(int) Math.round(first[0] * 0.55), (int) Math.round(first[1] * 0.55), (int) Math.round(first[2] * 0.55)};
            colors = new int[][] {first, second};
        }
        boolean[][] mask = new boolean[16][16];
        for (int[] row : EGG_ROWS) for (int x = row[1]; x <= row[2]; x++) mask[row[0]][x] = true;
        BufferedImage egg = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (!mask[y][x]) continue;
                boolean edge = !inside(mask, x + 1, y) || !inside(mask, x - 1, y) || !inside(mask, x, y + 1) || !inside(mask, x, y - 1);
                boolean spot = false;
                for (int[] s : SPOTS) if ((s[0] == x || s[0] + 1 == x) && s[1] == y) spot = true;
                int[] c = spot ? colors[1] : colors[0];
                if (edge) c = mul(colors[0], 0.42);
                else if (!inside(mask, x + 2, y) || !inside(mask, x, y + 2)) c = mul(c, 0.8);
                else if ((!inside(mask, x - 2, y) || !inside(mask, x, y - 2)) && x < 9 && y < 9) c = mul(c, 1.15);
                egg.setRGB(x, y, 0xFF000000 | c[0] << 16 | c[1] << 8 | c[2]);
            }
        }
        ImageIO.write(egg, "png", out);
    }

    private static boolean inside(boolean[][] mask, int x, int y) {
        return x >= 0 && y >= 0 && x < 16 && y < 16 && mask[y][x];
    }

    private static int[] mul(int[] c, double f) {
        int[] out = new int[3];
        for (int i = 0; i < 3; i++) out[i] = (int) Math.min(Math.max(Math.round(c[i] * f), 0), 255);
        return out;
    }

    /** Primeiro quadro de uma textura animada (quadros empilhados, cada um quadrado). */
    private static void quadro(File texture, File out) throws IOException {
        BufferedImage img = ImageIO.read(texture);
        BufferedImage first = new BufferedImage(img.getWidth(), img.getWidth(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < img.getWidth(); y++) for (int x = 0; x < img.getWidth(); x++) first.setRGB(x, y, img.getRGB(x, y));
        ImageIO.write(first, "png", out);
    }

    // ------------------------------------------------------------------------------------------------ JSON

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static double[] vec(JsonElement a) {
        double[] out = new double[3];
        if (a == null || !a.isJsonArray()) return out;
        JsonArray array = a.getAsJsonArray();
        for (int i = 0; i < Math.min(3, array.size()); i++) out[i] = toNumber(array.get(i), 0);
        return out;
    }

    private static JsonArray array(double... values) {
        JsonArray out = new JsonArray();
        for (double v : values) out.add(number(v));
        return out;
    }

    /** Arredonda como o toFixed do JavaScript (pelo valor exato do double, metade para cima). */
    private static double fixed(double v, int places) {
        return new BigDecimal(v).setScale(places, RoundingMode.HALF_UP).doubleValue();
    }

    /** Número inteiro quando dá, para o JSON sair igual ao do port.js (1 e não 1.0). */
    private static Number number(double v) {
        if (v == 0) return 0;
        if (v == Math.rint(v) && Math.abs(v) < 1e15) return (long) v;
        return v;
    }

    /** JSON com recuo de 2 espaços e um item por linha, como o JSON.stringify(x, null, 2) do port.js. */
    private static String json(JsonElement e, String indent) {
        String in = indent + "  ";
        if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.size() == 0) return "{}";
            List<String> items = new ArrayList<>();
            for (Map.Entry<String, JsonElement> entry : o.entrySet()) items.add(in + quote(entry.getKey()) + ": " + json(entry.getValue(), in));
            return "{\n" + String.join(",\n", items) + "\n" + indent + "}";
        }
        if (e.isJsonArray()) {
            JsonArray a = e.getAsJsonArray();
            if (a.isEmpty()) return "[]";
            List<String> items = new ArrayList<>();
            for (JsonElement x : a) items.add(in + json(x, in));
            return "[\n" + String.join(",\n", items) + "\n" + indent + "]";
        }
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
            double d = e.getAsDouble();
            if (d == 0) return "0";
            if (Math.abs(d) < 1e-6) {
                // o JavaScript escreve os muito pequenos com expoente: -8.881784197001252e-16
                String[] parts = Double.toString(d).split("E");
                return new BigDecimal(parts[0]).stripTrailingZeros().toPlainString() + "e" + parts[1];
            }
            return new BigDecimal(Double.toString(d)).stripTrailingZeros().toPlainString();
        }
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) return quote(e.getAsString());
        return e.toString();
    }

    private static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                default -> b.append(c);
            }
        }
        return b.append('"').toString();
    }
}
