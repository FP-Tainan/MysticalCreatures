package net.mysticalcreatures.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;

/**
 * O que toda criatura precisa ter, além da entidade: ovo, tabela de saque, nome nas duas línguas e as texturas de
 * cada variante. Um esquecimento aqui não derruba nada, só deixa um bicho rosa e preto, sem nome ou sem saque.
 */
public class CreatureDataGameTest {
    @GameTest
    public void everyCreatureHasEggLootNameAndTextures(GameTestHelper helper) {
        JsonObject pt = lang("pt_br"), en = lang("en_us");
        var loot = helper.getLevel().getServer().reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE);
        List<String> faltas = new ArrayList<>();
        for (Kind kind : Kind.all()) {
            if (kind.type() == null || !BuiltInRegistries.ENTITY_TYPE.getKey(kind.type()).equals(MysticalCreatures.id(kind.id))) faltas.add(kind.id + ": tipo");
            if (!MysticalCreatures.SPAWN_EGGS.containsKey(kind)) faltas.add(kind.id + ": ovo");
            // quem solta conforme a textura tem uma tabela por variante, e só elas
            for (String tabela : kind.lootByVariant ? kind.variants : lootOf(kind)) {
                if (loot.get(ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("entities/" + tabela))).isEmpty()) faltas.add(kind.id + ": saque " + tabela);
            }
            for (String chave : List.of("entity.mysticalcreatures." + kind.id, "item.mysticalcreatures." + kind.id + "_spawn_egg")) {
                if (!pt.has(chave)) faltas.add(kind.id + ": pt_br " + chave);
                if (!en.has(chave)) faltas.add(kind.id + ": en_us " + chave);
            }
            for (String variante : kind.variants) {
                if (!existe("textures/entity/" + variante + ".png")) faltas.add(kind.id + ": textura " + variante);
                if (kind.glowing.contains(variante) && !existe("textures/entity/" + variante + "_glow.png")) faltas.add(kind.id + ": brilho " + variante);
            }
            if (!existe("textures/item/" + kind.id + "_spawn_egg.png")) faltas.add(kind.id + ": desenho do ovo");
        }
        if (Kind.all().size() != 265) faltas.add("deviam ser 265 criaturas, há " + Kind.all().size());
        if (!faltas.isEmpty()) helper.fail("faltando: " + String.join("; ", faltas));
        helper.succeed();
    }

    /**
     * No 26.4 a tabela usa {@code "condition"} (um objeto) e {@code "modifier"}; as chaves de antes ({@code "conditions"},
     * {@code "functions"}, {@code "function"}) e o {@code {min, max}} sem tipo são ignorados ou recusados em silêncio, e o
     * saque perde a chance de pilhagem, a contagem ou a condição sem nenhum aviso.
     */
    @GameTest
    public void lootTablesUseTheCurrentFormat(GameTestHelper helper) {
        List<String> erros = new ArrayList<>();
        for (Kind kind : Kind.all()) {
            for (String tabela : kind.lootByVariant ? kind.variants : lootOf(kind)) {
                String caminho = "/data/mysticalcreatures/loot_table/entities/" + tabela + ".json";
                try (InputStream in = CreatureDataGameTest.class.getResourceAsStream(caminho)) {
                    if (in == null) erros.add(tabela + ": não existe");
                    else formatoAntigo(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)), tabela, erros);
                } catch (java.io.IOException e) {
                    erros.add(tabela + ": " + e.getMessage());
                }
            }
        }
        if (!erros.isEmpty()) helper.fail("saque no formato antigo: " + String.join("; ", erros));
        helper.succeed();
    }

    /**
     * Quem nasce sozinha tem de cair em algum bioma de verdade: uma etiqueta vazia ou um bioma de outro nome deixaria a
     * criatura sem spawn, sem erro nenhum. Toda etiqueta usada precisa ter algum bioma.
     */
    @GameTest
    public void everyWildCreatureFindsABiome(GameTestHelper helper) {
        var biomas = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).listElements().toList();
        List<String> erros = new ArrayList<>();
        for (Kind kind : Kind.all()) {
            if (!kind.spawnsNaturally()) continue;
            long quantos = biomas.stream()
                    .filter(b -> MysticalCreatures.spawnsIn(kind, b.key(), b::is, b.value().getBaseTemperature()))
                    .count();
            if (quantos == 0) erros.add(kind.id);
            for (TagKey<Biome> etiqueta : kind.biomeTags) {
                if (biomas.stream().noneMatch(b -> b.is(etiqueta))) erros.add(kind.id + ": etiqueta vazia " + etiqueta.location());
            }
        }
        if (!erros.isEmpty()) helper.fail("sem bioma para nascer: " + String.join("; ", erros));
        helper.succeed();
    }

    private static void formatoAntigo(JsonElement elemento, String tabela, List<String> erros) {
        if (elemento.isJsonArray()) {
            for (JsonElement e : elemento.getAsJsonArray()) formatoAntigo(e, tabela, erros);
            return;
        }
        if (!elemento.isJsonObject()) return;
        JsonObject objeto = elemento.getAsJsonObject();
        for (String chave : List.of("conditions", "functions", "function")) {
            if (objeto.has(chave)) erros.add(tabela + ": \"" + chave + "\"");
        }
        if (objeto.has("condition") && !objeto.get("condition").isJsonObject()) erros.add(tabela + ": \"condition\" que não é objeto");
        if (objeto.has("min") && objeto.has("max") && !objeto.has("type")) erros.add(tabela + ": {min, max} sem tipo");
        for (var campo : objeto.entrySet()) formatoAntigo(campo.getValue(), tabela, erros);
    }

    /** Na tribo Umvuthana o saque é o da máscara que cada um usa. */
    private static List<String> lootOf(Kind kind) {
        return switch (kind.mowz) {
            case UMVUTHANA -> List.of("umvuthana_fear", "umvuthana_rage", "umvuthana_bliss", "umvuthana_misery");
            case RAPTOR -> List.of("umvuthana_fury");
            case CRANE -> List.of("umvuthana_faith");
            default -> List.of(kind.id);
        };
    }

    private static boolean existe(String caminho) {
        return CreatureDataGameTest.class.getResource("/assets/mysticalcreatures/" + caminho) != null;
    }

    private static JsonObject lang(String língua) {
        try (InputStream in = CreatureDataGameTest.class.getResourceAsStream("/assets/mysticalcreatures/lang/" + língua + ".json")) {
            if (in == null) return new JsonObject();
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
