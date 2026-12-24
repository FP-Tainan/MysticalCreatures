package net.mysticalcreatures.test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.StoneStatue;

/**
 * As metas de IA do jogo leem atributos que não vêm em todo bicho: a isca lê o {@code tempt_range}, a mira lê o
 * {@code follow_range} e o golpe comum lê o {@code attack_damage}. Um bicho que use uma delas sem ter o atributo
 * derruba o servidor na primeira vez que pensa, e as provas que o põem parado (NoAI) não veem isso. A primeira prova
 * olha as metas de todos os bichos do mod sem pô-los no mundo; a segunda põe todos para pensar de verdade.
 */
public class MobAttributesGameTest {
    private static final Field METAS, ALVOS;

    static {
        try {
            METAS = Mob.class.getDeclaredField("goalSelector");
            ALVOS = Mob.class.getDeclaredField("targetSelector");
            METAS.setAccessible(true);
            ALVOS.setAccessible(true);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<Goal> metas(Mob bicho) throws IllegalAccessException {
        List<Goal> todas = new ArrayList<>();
        for (Field f : new Field[]{METAS, ALVOS}) {
            for (WrappedGoal meta : ((GoalSelector) f.get(bicho)).getAvailableGoals()) todas.add(meta.getGoal());
        }
        return todas;
    }

    @GameTest
    public void everyMobHasTheAttributesItsGoalsRead(GameTestHelper helper) throws IllegalAccessException {
        List<String> faltas = new ArrayList<>();
        int olhados = 0;
        for (EntityType<?> tipo : BuiltInRegistries.ENTITY_TYPE) {
            var id = BuiltInRegistries.ENTITY_TYPE.getKey(tipo);
            if (!id.getNamespace().equals(MysticalCreatures.MODID)) continue;
            Entity coisa = tipo.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
            if (!(coisa instanceof Mob bicho)) continue;
            olhados++;
            for (Goal meta : metas(bicho)) {
                Holder<Attribute> precisa = null;
                if (meta instanceof TemptGoal) precisa = Attributes.TEMPT_RANGE;
                else if (meta instanceof TargetGoal) precisa = Attributes.FOLLOW_RANGE;
                else if (meta instanceof MeleeAttackGoal) precisa = Attributes.ATTACK_DAMAGE;
                if (precisa != null && bicho.getAttribute(precisa) == null) {
                    faltas.add(id.getPath() + " (" + meta.getClass().getSimpleName() + " sem " + precisa.getRegisteredName() + ")");
                }
            }
            bicho.discard();
        }
        if (olhados < Kind.all().size()) helper.fail("devia olhar os " + Kind.all().size() + " bichos do mod, olhou " + olhados);
        if (!faltas.isEmpty()) helper.fail("bichos sem o atributo que a IA lê: " + String.join(", ", faltas));
        helper.succeed();
    }

    /**
     * Todos os bichos do mod, com IA ligada, pensando por dois segundos: a meta que lê um atributo que falta, ou que
     * quebra de outro jeito ao pensar, derruba a prova aqui e não no mundo do jogador.
     */
    /**
     * Num lote só dela: as 89 juntas brigam (os goblins acordam o grupo, o engenheiro joga bomba) e, ao lado de outra
     * prova, feririam o aldeão dela ou entrariam nas contagens.
     */
    @GameTest(environment = "mysticalcreatures:every_creature", maxTicks = 80)
    public void everyCreatureThinksWithoutCrashing(GameTestHelper helper) {
        List<Creature> todos = new ArrayList<>();
        int i = 0;
        for (Kind kind : Kind.all()) {
            Creature bicho = helper.spawn(kind.type(), new BlockPos(1 + (i % 6), 2, 1 + (i / 6) % 6));
            todos.add(bicho);
            i++;
        }
        helper.runAfterDelay(40, () -> {
            List<String> mortos = new ArrayList<>();
            // a estátua fica no lugar de quem virou pedra: o troll ao sol, e quem cruzou o olhar com a górgona
            List<EntityType<?>> pedra = new ArrayList<>();
            for (StoneStatue estatua : helper.getLevel().getEntitiesOfClass(StoneStatue.class, helper.getBounds().inflate(32.0))) {
                pedra.add(StoneStatue.typeOf(estatua.captiveData()));
                estatua.discard();
            }
            for (Creature bicho : todos) {
                // o grobô que apanha (da cauda do bruto lagarto, por exemplo) se explode: some sem morrer, e é de propósito
                if (bicho.isRemoved() && bicho.getRemovalReason() != Entity.RemovalReason.KILLED && bicho.kind().goblin != Kind.Goblin.GROBOT && !pedra.contains(bicho.getType())) mortos.add(bicho.kind().id);
                bicho.discard();
            }
            if (!mortos.isEmpty()) helper.fail("sumiram sem morrer: " + String.join(", ", mortos));
            helper.succeed();
        });
    }
}
