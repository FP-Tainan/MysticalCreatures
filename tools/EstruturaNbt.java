import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Lê e reescreve os moldes de estrutura (.nbt com gzip) dos mods originais, sem depender do jogo.
 *
 * <pre>
 * java tools/EstruturaNbt.java mostra &lt;molde.nbt&gt;
 *     tamanho, versão, blocos da paleta (com a contagem), entidades e block entities
 * java tools/EstruturaNbt.java troca &lt;entrada.nbt&gt; &lt;saída.nbt&gt; &lt;mapa.txt&gt;
 *     troca todo texto igual a uma chave do mapa (linhas "velho=novo"; # comenta): ids de bloco da paleta, ids de
 *     entidade, tabelas de saque, pools de jigsaw. Um texto que sobrar com um espaço de nomes da lista "proibidos"
 *     (linha "proibido=theorcs") faz a troca falhar, para nada do mod original passar sem querer. Uma linha
 *     "tira=Chave" apaga essa chave de todo mapa do molde (o lixo do NeoForge nas entidades, a vida gravada). Uma linha
 *     "estado=mod:*_lamp[face=ceiling] > minecraft:lantern[hanging=true]" troca o bloco da paleta com o estado: vale a
 *     primeira que casa (nome com *, e as propriedades pedidas), e "facing=@" copia o valor do bloco original.
 * java tools/EstruturaNbt.java textos &lt;espaço&gt; &lt;molde.nbt&gt;...
 *     os textos com aquele espaço de nomes ("goblins_tyranny:"), com a contagem, somando os moldes: a base do mapa
 * </pre>
 *
 * O jogo atualiza o resto do molde (blocos e entidades do próprio jogo) pela versão gravada nele, ao carregar.
 */
public class EstruturaNbt {
    public static void main(String[] args) throws IOException {
        switch (args[0]) {
            case "mostra" -> mostra(Path.of(args[1]));
            case "troca" -> troca(Path.of(args[1]), Path.of(args[2]), Path.of(args[3]));
            case "textos" -> textos(args[1], java.util.Arrays.stream(args, 2, args.length).map(Path::of).toList());
            default -> throw new IllegalArgumentException("uso: mostra <nbt> | troca <entrada> <saída> <mapa>");
        }
    }

    // ---------------------------------------------------------------- leitura e escrita

    /** Um nó: o tipo da etiqueta e o valor (mapa, lista, texto, número ou vetor). */
    record Tag(int type, Object value) {}

    static Tag read(Path file) throws IOException {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(Files.readAllBytes(file))))) {
            int type = in.readByte();
            in.readUTF();
            return readPayload(in, type);
        }
    }

    static void write(Path file, Tag root) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
            out.writeByte(root.type);
            out.writeUTF("");
            writePayload(out, root);
        }
        Files.write(file, bytes.toByteArray());
    }

    static Tag readPayload(DataInputStream in, int type) throws IOException {
        return switch (type) {
            case 1 -> new Tag(1, in.readByte());
            case 2 -> new Tag(2, in.readShort());
            case 3 -> new Tag(3, in.readInt());
            case 4 -> new Tag(4, in.readLong());
            case 5 -> new Tag(5, in.readFloat());
            case 6 -> new Tag(6, in.readDouble());
            case 7 -> {
                byte[] array = new byte[in.readInt()];
                in.readFully(array);
                yield new Tag(7, array);
            }
            case 8 -> new Tag(8, in.readUTF());
            case 9 -> {
                int elementType = in.readByte();
                int size = in.readInt();
                List<Tag> list = new ArrayList<>();
                for (int i = 0; i < size; i++) list.add(readPayload(in, elementType));
                yield new Tag(9, new ListTag(elementType, list));
            }
            case 10 -> {
                Map<String, Tag> map = new LinkedHashMap<>();
                for (int child = in.readByte(); child != 0; child = in.readByte()) {
                    String name = in.readUTF();
                    map.put(name, readPayload(in, child));
                }
                yield new Tag(10, map);
            }
            case 11 -> {
                int[] array = new int[in.readInt()];
                for (int i = 0; i < array.length; i++) array[i] = in.readInt();
                yield new Tag(11, array);
            }
            case 12 -> {
                long[] array = new long[in.readInt()];
                for (int i = 0; i < array.length; i++) array[i] = in.readLong();
                yield new Tag(12, array);
            }
            default -> throw new IOException("etiqueta desconhecida " + type);
        };
    }

    record ListTag(int elementType, List<Tag> items) {}

    @SuppressWarnings("unchecked")
    static void writePayload(DataOutputStream out, Tag tag) throws IOException {
        switch (tag.type) {
            case 1 -> out.writeByte((Byte) tag.value);
            case 2 -> out.writeShort((Short) tag.value);
            case 3 -> out.writeInt((Integer) tag.value);
            case 4 -> out.writeLong((Long) tag.value);
            case 5 -> out.writeFloat((Float) tag.value);
            case 6 -> out.writeDouble((Double) tag.value);
            case 7 -> {
                byte[] array = (byte[]) tag.value;
                out.writeInt(array.length);
                out.write(array);
            }
            case 8 -> out.writeUTF((String) tag.value);
            case 9 -> {
                ListTag list = (ListTag) tag.value;
                out.writeByte(list.items.isEmpty() ? 0 : list.elementType);
                out.writeInt(list.items.size());
                for (Tag item : list.items) writePayload(out, item);
            }
            case 10 -> {
                for (Map.Entry<String, Tag> entry : ((Map<String, Tag>) tag.value).entrySet()) {
                    out.writeByte(entry.getValue().type);
                    out.writeUTF(entry.getKey());
                    writePayload(out, entry.getValue());
                }
                out.writeByte(0);
            }
            case 11 -> {
                int[] array = (int[]) tag.value;
                out.writeInt(array.length);
                for (int value : array) out.writeInt(value);
            }
            case 12 -> {
                long[] array = (long[]) tag.value;
                out.writeInt(array.length);
                for (long value : array) out.writeLong(value);
            }
            default -> throw new IOException("etiqueta desconhecida " + tag.type);
        }
    }

    // ---------------------------------------------------------------- mostra

    @SuppressWarnings("unchecked")
    static Map<String, Tag> compound(Tag tag) {
        return (Map<String, Tag>) tag.value;
    }

    static List<Tag> list(Tag tag) {
        return tag == null ? List.of() : ((ListTag) tag.value).items;
    }

    static void mostra(Path file) throws IOException {
        Map<String, Tag> root = compound(read(file));
        System.out.println("versão " + (root.containsKey("DataVersion") ? root.get("DataVersion").value : "?") + ", tamanho " + text(root.get("size")));
        List<Tag> palette = root.containsKey("palette") ? list(root.get("palette")) : list(root.get("palettes")).isEmpty() ? List.of() : list(list(root.get("palettes")).getFirst());
        int[] counts = new int[palette.size()];
        Map<String, Integer> blockEntities = new TreeMap<>();
        for (Tag block : list(root.get("blocks"))) {
            Map<String, Tag> b = compound(block);
            counts[(Integer) b.get("state").value]++;
            if (b.containsKey("nbt")) {
                Map<String, Tag> nbt = compound(b.get("nbt"));
                String id = nbt.containsKey("id") ? (String) nbt.get("id").value : "?";
                String extra = nbt.containsKey("LootTable") ? " saque " + nbt.get("LootTable").value
                        : nbt.containsKey("pool") ? " pool " + nbt.get("pool").value + " nome " + text(nbt.get("name")) + " alvo " + text(nbt.get("target")) + " vira " + text(nbt.get("final_state"))
                        : "";
                blockEntities.merge(id + extra, 1, Integer::sum);
            }
        }
        System.out.println("paleta:");
        for (int i = 0; i < palette.size(); i++) {
            Map<String, Tag> state = compound(palette.get(i));
            // até a versão 5005 as chaves eram Name e Properties; dali em diante, id e properties
            Tag name = state.containsKey("id") ? state.get("id") : state.get("Name");
            Tag properties = state.containsKey("properties") ? state.get("properties") : state.get("Properties");
            System.out.println("  " + counts[i] + " × " + name.value + (properties != null ? text(properties) : ""));
        }
        System.out.println("block entities:");
        blockEntities.forEach((k, v) -> System.out.println("  " + v + " × " + k));
        System.out.println("entidades:");
        for (Tag entity : list(root.get("entities"))) {
            Map<String, Tag> e = compound(entity);
            Map<String, Tag> nbt = compound(e.get("nbt"));
            System.out.println("  " + nbt.get("id").value + " em " + text(e.get("pos")) + " " + text(entity).length() + " letras de NBT");
        }
    }

    static String text(Tag tag) {
        if (tag == null) return "-";
        return switch (tag.type) {
            case 9 -> {
                StringBuilder s = new StringBuilder("[");
                for (Tag item : list(tag)) s.append(s.length() > 1 ? "," : "").append(text(item));
                yield s.append(']').toString();
            }
            case 10 -> {
                StringBuilder s = new StringBuilder("{");
                compound(tag).forEach((k, v) -> s.append(s.length() > 1 ? "," : "").append(k).append(':').append(text(v)));
                yield s.append('}').toString();
            }
            case 8 -> "\"" + tag.value + "\"";
            case 7 -> "bytes" + ((byte[]) tag.value).length;
            case 11 -> "ints" + ((int[]) tag.value).length;
            case 12 -> "longs" + ((long[]) tag.value).length;
            default -> String.valueOf(tag.value);
        };
    }

    // ---------------------------------------------------------------- troca

    static void troca(Path in, Path out, Path mapFile) throws IOException {
        Map<String, String> map = new LinkedHashMap<>();
        List<String> forbidden = new ArrayList<>();
        List<String> drop = new ArrayList<>();
        List<StateRule> states = new ArrayList<>();
        for (String line : Files.readAllLines(mapFile, StandardCharsets.UTF_8)) {
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] sides = line.split("=", 2);
            if (sides[0].strip().equals("proibido")) forbidden.add(sides[1].strip() + ":");
            else if (sides[0].strip().equals("tira")) drop.add(sides[1].strip());
            else if (sides[0].strip().equals("estado")) states.add(StateRule.parse(sides[1]));
            else map.put(sides[0].strip(), sides[1].strip());
        }
        Tag root = read(in);
        int[] changed = {0};
        Tag result = rewrite(root, map, drop, states, changed);
        List<String> left = new ArrayList<>();
        collect(result, forbidden, left);
        if (!left.isEmpty()) throw new IllegalStateException(in.getFileName() + ": sobrou do mod original " + left);
        Files.createDirectories(out.toAbsolutePath().getParent());
        write(out, result);
        System.out.println(in.getFileName() + " -> " + out.getFileName() + ": " + changed[0] + " trocas");
    }

    /** Uma linha "estado": o bloco (com *) e as propriedades que pede, e o bloco e as propriedades que põe. */
    record StateRule(String name, Map<String, String> needs, String to, Map<String, String> sets) {
        static StateRule parse(String line) {
            String[] sides = line.split(">", 2);
            return new StateRule(name(sides[0]).replace(".", "\\.").replace("*", ".*"), properties(sides[0]), name(sides[1]), properties(sides[1]));
        }

        private static String name(String side) {
            return side.strip().split("\\[", 2)[0];
        }

        private static Map<String, String> properties(String side) {
            Map<String, String> properties = new LinkedHashMap<>();
            String[] parts = side.strip().split("\\[", 2);
            if (parts.length == 2) for (String pair : parts[1].replace("]", "").split(",")) properties.put(pair.split("=")[0].strip(), pair.split("=")[1].strip());
            return properties;
        }

        /** O estado novo, ou null se a regra não serve para este. */
        Tag apply(Map<String, Tag> state) {
            Map<String, Tag> old = state.containsKey("Properties") ? compound(state.get("Properties")) : Map.of();
            if (!((String) state.get("Name").value).matches(this.name)) return null;
            for (Map.Entry<String, String> need : this.needs.entrySet()) {
                if (!old.containsKey(need.getKey()) || !need.getValue().equals(old.get(need.getKey()).value)) return null;
            }
            Map<String, Tag> properties = new LinkedHashMap<>();
            this.sets.forEach((key, value) -> properties.put(key, value.equals("@") ? old.get(key) : new Tag(8, value)));
            Map<String, Tag> result = new LinkedHashMap<>();
            result.put("Name", new Tag(8, this.to));
            if (!properties.isEmpty()) result.put("Properties", new Tag(10, properties));
            return new Tag(10, result);
        }
    }

    static Tag rewrite(Tag tag, Map<String, String> map, List<String> drop, List<StateRule> states, int[] changed) {
        return switch (tag.type) {
            case 8 -> {
                String value = (String) tag.value;
                String to = map.get(value);
                if (to == null) yield tag;
                changed[0]++;
                yield new Tag(8, to);
            }
            case 9 -> {
                ListTag list = (ListTag) tag.value;
                List<Tag> items = new ArrayList<>();
                for (Tag item : list.items) items.add(rewrite(item, map, drop, states, changed));
                yield new Tag(9, new ListTag(list.elementType, items));
            }
            case 10 -> {
                if (compound(tag).get("Name") instanceof Tag name && name.type == 8) {
                    for (StateRule rule : states) {
                        Tag state = rule.apply(compound(tag));
                        if (state == null) continue;
                        changed[0]++;
                        yield state;
                    }
                }
                Map<String, Tag> copy = new LinkedHashMap<>();
                compound(tag).forEach((k, v) -> {
                    if (drop.contains(k)) changed[0]++;
                    else copy.put(k, rewrite(v, map, drop, states, changed));
                });
                yield new Tag(10, copy);
            }
            default -> tag;
        };
    }

    static void textos(String namespace, List<Path> files) throws IOException {
        Map<String, Integer> found = new TreeMap<>();
        for (Path file : files) count(read(file), namespace, found);
        found.forEach((text, n) -> System.out.println(n + "\t" + text));
    }

    static void count(Tag tag, String namespace, Map<String, Integer> found) {
        switch (tag.type) {
            case 8 -> { if (((String) tag.value).contains(namespace)) found.merge((String) tag.value, 1, Integer::sum); }
            case 9 -> list(tag).forEach(item -> count(item, namespace, found));
            case 10 -> compound(tag).values().forEach(item -> count(item, namespace, found));
            default -> { }
        }
    }

    static void collect(Tag tag, List<String> forbidden, List<String> left) {
        switch (tag.type) {
            case 8 -> {
                String value = (String) tag.value;
                for (String prefix : forbidden) if (value.contains(prefix) && !left.contains(value)) left.add(value);
            }
            case 9 -> list(tag).forEach(item -> collect(item, forbidden, left));
            case 10 -> compound(tag).values().forEach(item -> collect(item, forbidden, left));
            default -> { }
        }
    }
}
