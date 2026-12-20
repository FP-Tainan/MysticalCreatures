import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Converte as tabelas de saque dos mods originais (1.20 e 1.21) para o formato do 26.4 e grava em
 * {@code src/main/resources/data/mysticalcreatures/loot_table/entities/<id>.json}.
 *
 * <p>Uso, na raiz do projeto (o Gson vem do cache do Gradle):
 * <pre>java -cp &lt;gson.jar&gt; tools/ConverteSaque.java tools/saques.txt</pre>
 *
 * <p>O arquivo de pares tem uma linha por tabela, {@code <id no porte> = <caminho da tabela original>}, e linhas
 * {@code item <id original> = <id no 26.4>} para trocar itens que mudaram de nome ou que são de outro mod.
 * Linhas começadas por {@code #} são comentário. Item que não é do {@code minecraft:} e não tem troca derruba a
 * conversão, para nada sair apontando para um mod que não existe. Troca por {@code -} tira a entrada (item do mod original
 * que ainda não existe aqui); pool que fica sem entrada sai junto. Troca por {@code vazio} põe uma entrada vazia com
 * o mesmo peso (o item saiu, mas a chance das outras entradas da pool continua a mesma); pool que só fica com
 * entradas vazias por causa dessa troca também sai.
 *
 * <p>No 26.4 a condição é {@code "condition"} (uma só; várias vão num {@code minecraft:all_of}) e as funções vão em
 * {@code "modifier"}. As chaves antigas {@code "conditions"}/{@code "functions"} são ignoradas em silêncio pelo jogo,
 * e é isso que este conversor evita.
 */
public class ConverteSaque {
    private static final Map<String, String> ITENS = new LinkedHashMap<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static void main(String[] args) throws IOException {
        Path pares = Path.of(args.length > 0 ? args[0] : "tools/saques.txt");
        Path saída = Path.of("src/main/resources/data/mysticalcreatures/loot_table/entities");
        Map<String, Path> tabelas = new LinkedHashMap<>();
        for (String linha : Files.readAllLines(pares, StandardCharsets.UTF_8)) {
            linha = linha.strip();
            if (linha.isEmpty() || linha.startsWith("#")) continue;
            String[] lados = linha.split("=", 2);
            String esquerda = lados[0].strip(), direita = lados[1].strip();
            if (esquerda.startsWith("item ")) ITENS.put(esquerda.substring(5).strip(), direita);
            else tabelas.put(esquerda, Path.of(direita));
        }
        for (Map.Entry<String, Path> par : tabelas.entrySet()) {
            String id = par.getKey();
            JsonObject original = JsonParser.parseString(Files.readString(par.getValue(), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject nova = new JsonObject();
            nova.addProperty("type", "minecraft:entity");
            JsonArray pools = new JsonArray();
            if (original.has("pools")) for (JsonElement pool : original.getAsJsonArray("pools")) {
                JsonObject convertida = converte(pool, id).getAsJsonObject();
                JsonArray entradas = convertida.getAsJsonArray("entries");
                boolean trocouPorVazio = false;
                for (JsonElement e : pool.getAsJsonObject().getAsJsonArray("entries")) trocouPorVazio |= e.isJsonObject() && vazia(e.getAsJsonObject());
                if (!entradas.isEmpty() && !(trocouPorVazio && sóVazias(entradas))) pools.add(convertida);
            }
            nova.add("pools", pools);
            if (original.has("functions")) nova.add("modifier", funções(original.getAsJsonArray("functions"), id));
            nova.addProperty("random_sequence", "mysticalcreatures:entities/" + id);
            Files.writeString(saída.resolve(id + ".json"), GSON.toJson(nova) + "\n", StandardCharsets.UTF_8);
            System.out.println(id + " <- " + par.getValue().getFileName());
        }
    }

    /** Copia o objeto trocando as chaves antigas pelas novas; desce em tudo. */
    private static JsonElement converte(JsonElement elemento, String id) {
        if (elemento.isJsonArray()) {
            JsonArray nova = new JsonArray();
            for (JsonElement e : elemento.getAsJsonArray()) if (!sai(e)) nova.add(converte(e, id));
            return nova;
        }
        if (!elemento.isJsonObject()) return número(elemento);
        JsonObject velho = elemento.getAsJsonObject(), novo = new JsonObject();
        if (vazia(velho)) {
            novo.addProperty("type", "minecraft:empty");
            if (velho.has("weight")) novo.add("weight", número(velho.get("weight")));
            return novo;
        }
        for (Map.Entry<String, JsonElement> campo : velho.entrySet()) {
            String chave = campo.getKey();
            JsonElement valor = campo.getValue();
            switch (chave) {
                case "functions" -> novo.add("modifier", funções(valor.getAsJsonArray(), id));
                case "conditions" -> novo.add("condition", condições(valor.getAsJsonArray(), id));
                case "name" -> {
                    String tipo = velho.has("type") ? velho.get("type").getAsString() : "";
                    // no 26.4 a entrada de etiqueta lista os itens em "items", com # na frente
                    if (tipo.endsWith("tag")) novo.add("items", new JsonPrimitive("#" + valor.getAsString()));
                    else novo.add("name", new JsonPrimitive(tipo.endsWith("item") ? item(valor.getAsString(), id) : valor.getAsString()));
                }
                default -> novo.add(chave, converte(valor, id));
            }
        }
        // o 26.4 não aceita mais {min, max} sem tipo: é o uniforme de antes
        if (!novo.has("type") && novo.has("min") && novo.has("max")) {
            JsonObject uniforme = new JsonObject();
            uniforme.addProperty("type", "minecraft:uniform");
            novo.entrySet().forEach(c -> uniforme.add(c.getKey(), c.getValue()));
            return uniforme;
        }
        return novo;
    }

    private static JsonArray funções(JsonArray velhas, String id) {
        JsonArray novas = new JsonArray();
        for (JsonElement e : velhas) {
            JsonObject velha = e.getAsJsonObject(), nova = new JsonObject();
            String tipo = velha.get("function").getAsString();
            if (!tipo.contains(":")) tipo = "minecraft:" + tipo;
            if (tipo.equals("minecraft:looting_enchant")) {
                nova.addProperty("type", "minecraft:enchanted_count_increase");
                nova.addProperty("enchantment", "minecraft:looting");
            } else if (tipo.equals("minecraft:set_nbt")) {
                throw new IllegalStateException(id + ": set_nbt não tem conversão automática");
            } else {
                nova.addProperty("type", tipo);
            }
            for (Map.Entry<String, JsonElement> campo : velha.entrySet()) {
                if (campo.getKey().equals("function")) continue;
                if (campo.getKey().equals("add") && !campo.getValue().getAsBoolean()) continue;
                if (campo.getKey().equals("conditions")) nova.add("condition", condições(campo.getValue().getAsJsonArray(), id));
                else nova.add(campo.getKey(), converte(campo.getValue(), id));
            }
            novas.add(nova);
        }
        return novas;
    }

    private static JsonObject condições(JsonArray velhas, String id) {
        List<JsonObject> novas = new java.util.ArrayList<>();
        for (JsonElement e : velhas) novas.add(condição(e.getAsJsonObject(), id));
        if (novas.size() == 1) return novas.getFirst();
        JsonObject todas = new JsonObject();
        todas.addProperty("type", "minecraft:all_of");
        JsonArray termos = new JsonArray();
        novas.forEach(termos::add);
        todas.add("terms", termos);
        return todas;
    }

    private static JsonObject condição(JsonObject velha, String id) {
        String tipo = velha.has("condition") ? velha.get("condition").getAsString() : velha.get("type").getAsString();
        if (!tipo.contains(":")) tipo = "minecraft:" + tipo;
        JsonObject nova = new JsonObject();
        if (tipo.equals("minecraft:random_chance_with_looting")) {
            float chance = velha.get("chance").getAsFloat(), porNível = velha.get("looting_multiplier").getAsFloat();
            nova.addProperty("type", "minecraft:random_chance_with_enchanted_bonus");
            JsonObject linear = new JsonObject();
            linear.addProperty("type", "minecraft:linear");
            linear.addProperty("base", chance + porNível);
            linear.addProperty("per_level_above_first", porNível);
            nova.add("enchanted_chance", linear);
            nova.addProperty("enchantment", "minecraft:looting");
            nova.addProperty("unenchanted_chance", chance);
            return nova;
        }
        nova.addProperty("type", tipo);
        for (Map.Entry<String, JsonElement> campo : velha.entrySet()) {
            String chave = campo.getKey();
            if (chave.equals("condition") || chave.equals("type")) continue;
            if (chave.equals("terms")) {
                JsonArray termos = new JsonArray();
                for (JsonElement t : campo.getValue().getAsJsonArray()) termos.add(condição(t.getAsJsonObject(), id));
                nova.add("terms", termos);
            } else if (chave.equals("term")) {
                nova.add("term", condição(campo.getValue().getAsJsonObject(), id));
            } else {
                nova.add(chave, converte(campo.getValue(), id));
            }
        }
        return nova;
    }

    /** Entrada de item cujo nome tem troca por {@code vazio}. */
    private static boolean vazia(JsonObject o) {
        if (!o.has("name") || !o.has("type") || !o.get("type").getAsString().endsWith("item")) return false;
        String nome = o.get("name").getAsString();
        if (!nome.contains(":")) nome = "minecraft:" + nome;
        return "vazio".equals(ITENS.get(nome));
    }

    private static boolean sóVazias(JsonArray entradas) {
        for (JsonElement e : entradas) if (!"minecraft:empty".equals(e.getAsJsonObject().get("type").getAsString())) return false;
        return true;
    }

    /** Entrada de item cujo nome tem troca por {@code -}. */
    private static boolean sai(JsonElement e) {
        if (!e.isJsonObject()) return false;
        JsonObject o = e.getAsJsonObject();
        if (!o.has("name") || !o.has("type") || !o.get("type").getAsString().endsWith("item")) return false;
        String nome = o.get("name").getAsString();
        if (!nome.contains(":")) nome = "minecraft:" + nome;
        return "-".equals(ITENS.get(nome));
    }

    private static String item(String nome, String id) {
        if (!nome.contains(":")) nome = "minecraft:" + nome;
        if (ITENS.containsKey(nome)) return ITENS.get(nome);
        if (!nome.startsWith("minecraft:")) throw new IllegalStateException(id + ": item de outro mod sem troca: " + nome);
        return nome;
    }

    /** 2.0 vira 2: os contadores inteiros do 26.4 leem melhor assim, e o arquivo fica igual ao do jogo. */
    private static JsonElement número(JsonElement e) {
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
            double d = e.getAsDouble();
            if (d == Math.rint(d) && Math.abs(d) < 1.0e9) return new JsonPrimitive((long) d);
        }
        return e;
    }
}
