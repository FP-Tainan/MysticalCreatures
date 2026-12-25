package net.mysticalcreatures.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.EggBlock;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.world.NestFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.biome.Biomes;
import net.mysticalcreatures.entity.BeastBall;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.LuminousItems;
import net.mysticalcreatures.item.RareBeastItems;

/**
 * As feras raras do Luminous Beasts na fatia 12: a fênix que atira e renasce filhote, a serpente que seca fora d'água e
 * ruge, os reis cogumelo e a infecção, a Sombra domada do ovo e os itens (pena de fênix, trouxa de esporos).
 */
public class RareBeastsGameTest {
    /** Chão de pedra em y = 1, de (x0, z0) a (x1, z1). */
    private static void floor(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
    }

    private static AABB area(GameTestHelper helper) {
        return new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16.0);
    }

    /** Só a área da própria prova: no lote padrão as provas vizinhas ficam a menos de 16 blocos. */
    private static AABB own(GameTestHelper helper) {
        return helper.getBounds().inflate(2.0);
    }

    /**
     * Um jogador de sobrevivência de verdade na lista do servidor, que pode morrer e ser caçado. O do jogo
     * (makeMockServerPlayerInLevel) é sempre criativo e fica invulnerável até o cliente "carregar".
     */
    private static ServerPlayer survivor(GameTestHelper helper, double x, double y, double z) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-survivor"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        player.snapTo(helper.absoluteVec(new Vec3(x, y, z)), 0.0F, 0.0F);
        Guests.welcome(helper, player);
        return player;
    }

    /** A fênix morta some no 12º tick da morte e deixa o filhote no lugar; a do vento, o filhote do vento. */
    @GameTest(maxTicks = 100)
    public void phoenixIsRebornAsABaby(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        ServerLevel level = helper.getLevel();
        Creature phoenix = helper.spawnWithNoFreeWill(Kind.byId("phoenix").type(), new Vec3(2.5, 2, 2.5));
        Creature wind = helper.spawnWithNoFreeWill(Kind.byId("wind_phoenix").type(), new Vec3(5.5, 2, 5.5));
        phoenix.kill(level);
        wind.kill(level);
        helper.succeedWhen(() -> {
            helper.assertTrue(phoenix.isRemoved() && wind.isRemoved(), "a fênix morta não sumiu");
            List<Creature> babies = level.getEntitiesOfClass(Creature.class, area(helper), c -> c.kind().id.equals("baby_phoenix"));
            List<Creature> windBabies = level.getEntitiesOfClass(Creature.class, area(helper), c -> c.kind().id.equals("baby_wind_phoenix"));
            helper.assertTrue(babies.size() == 1 && windBabies.size() == 1, "renasceram " + babies.size() + " e " + windBabies.size() + " filhotes, não 1 e 1");
            helper.assertTrue(babies.getFirst().getMaxHealth() == 80.0F && windBabies.getFirst().getMaxHealth() == 100.0F, "o filhote não tem a vida do original");
        });
    }

    /** O filhote morre de vez: some sem renascer. */
    @GameTest(maxTicks = 100)
    public void babyPhoenixDiesForGood(GameTestHelper helper) {
        floor(helper, 0, 0, 4, 4);
        ServerLevel level = helper.getLevel();
        Creature baby = helper.spawnWithNoFreeWill(Kind.byId("baby_phoenix").type(), new Vec3(2.5, 2, 2.5));
        baby.kill(level);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(baby.isRemoved(), "o filhote morto não sumiu");
            helper.assertTrue(level.getEntitiesOfClass(Creature.class, area(helper), c -> c.kind().beast == Kind.Beast.PHOENIX).isEmpty(), "o filhote renasceu");
            helper.succeed();
        });
    }

    /** A fênix atira bolas de fogo de longe em quem caça. */
    @GameTest(maxTicks = 200)
    public void phoenixShootsFireballs(GameTestHelper helper) {
        floor(helper, 0, 0, 7, 7);
        Creature phoenix = helper.spawn(Kind.byId("phoenix").type(), new Vec3(1.5, 4, 1.5));
        Villager victim = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(6.5, 2, 6.5));
        phoenix.setTarget(victim);
        boolean[] shot = {false};
        helper.onEachTick(() -> {
            if (!helper.getLevel().getEntitiesOfClass(BeastBall.class, area(helper), b -> b.type() == BeastBall.Type.PHOENIX_FIRE).isEmpty()) shot[0] = true;
        });
        helper.succeedWhen(() -> helper.assertTrue(shot[0], "a fênix não atirou"));
    }

    /** A bola de fogo da fênix explode no chão sem quebrar nada. */
    @GameTest(maxTicks = 100)
    public void phoenixFireballSparesBlocks(GameTestHelper helper) {
        floor(helper, 0, 0, 4, 4);
        ServerLevel level = helper.getLevel();
        Creature phoenix = helper.spawnWithNoFreeWill(Kind.byId("phoenix").type(), new Vec3(2.5, 6, 2.5));
        BeastBall ball = new BeastBall(level, phoenix, BeastBall.Type.PHOENIX_FIRE);
        Vec3 from = helper.absoluteVec(new Vec3(2.5, 4, 2.5));
        ball.setPos(from.x, from.y, from.z);
        ball.shoot(0.0, -1.0, 0.0, 1.0F, 0.0F);
        level.addFreshEntity(ball);
        helper.succeedWhen(() -> {
            helper.assertTrue(ball.isRemoved(), "a bola ainda voa");
            for (int x = 0; x <= 4; x++) {
                for (int z = 0; z <= 4; z++) helper.assertBlockPresent(Blocks.STONE, new BlockPos(x, 1, z));
            }
        });
    }

    /** Fora d'água, a serpente leva 15 de dano a cada segundo (14,4 depois da armadura, como no original). */
    @GameTest(maxTicks = 60)
    public void seaViperDriesOut(GameTestHelper helper) {
        floor(helper, 0, 0, 4, 4);
        Creature viper = helper.spawnWithNoFreeWill(Kind.byId("sea_viper").type(), new Vec3(2.5, 2, 2.5));
        helper.runAfterDelay(25, () -> {
            float lost = viper.getMaxHealth() - viper.getHealth();
            helper.assertTrue(lost > 14.0F && lost <= 15.0F, "fora d'água a serpente perdeu " + lost + " de vida, não uns 15");
            helper.succeed();
        });
    }

    /**
     * Com metade da vida e um jogador perto, a serpente se debate e, 30 ticks depois, ruge: 3 de dano, Cegueira e um
     * empurrão no jogador, Graça do Golfinho nela.
     */
    @GameTest(maxTicks = 400)
    public void seaViperRoarsWhenWeak(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) {
            for (int z = 0; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                for (int y = 1; y <= 3; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.WATER);
            }
        }
        Creature viper = helper.spawnWithNoFreeWill(Kind.byId("sea_viper").type(), new Vec3(3.5, 1, 3.5));
        viper.setHealth(90.0F);
        ServerPlayer player = survivor(helper, 5.5, 1, 5.5);
        boolean[] thrashed = {false};
        helper.onEachTick(() -> {
            if (viper.action() == Creature.Action.THRASH) thrashed[0] = true;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(thrashed[0], "a serpente não se debateu");
            helper.assertTrue(player.getHealth() <= player.getMaxHealth() - 3.0F, "o rugido deu " + (player.getMaxHealth() - player.getHealth()) + " de dano, não 3");
            helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), "o rugido não cegou");
            helper.assertTrue(viper.hasEffect(MobEffects.DOLPHINS_GRACE), "a serpente não ganhou a Graça do Golfinho");
            // só chega aqui quando tudo passou: aí o jogador sai
            helper.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    /** A infecção fere 2 por segundo; o rei cogumelo não pega. */
    @GameTest(maxTicks = 60)
    public void infectionHurtsButNotTheKings(GameTestHelper helper) {
        floor(helper, 0, 0, 4, 4);
        Villager victim = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(1.5, 2, 1.5));
        Creature king = helper.spawnWithNoFreeWill(Kind.byId("crimson_mushlin_king").type(), new Vec3(3.5, 2, 3.5));
        RareBeastItems.infect(victim, RareBeastItems.INFECTION, 120, null);
        RareBeastItems.infect(king, RareBeastItems.WARPED_INFECTION, 120, null);
        helper.assertFalse(king.hasEffect(RareBeastItems.WARPED_INFECTION), "o rei pegou a infecção");
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(victim.getHealth() == victim.getMaxHealth() - 2.0F, "a infecção deu " + (victim.getMaxHealth() - victim.getHealth()) + " de dano, não 2");
            helper.succeed();
        });
    }

    /** O cuspe do rei cogumelo infecta quem está perto de onde cai. */
    @GameTest(maxTicks = 100)
    public void kingSpitInfectsAround(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        ServerLevel level = helper.getLevel();
        Creature king = helper.spawnWithNoFreeWill(Kind.byId("warped_mushlin_king").type(), new Vec3(1.5, 2, 1.5));
        Villager near = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(4.5, 2, 3.5));
        BeastBall spit = new BeastBall(level, king, BeastBall.Type.WARPED_SPIT);
        Vec3 from = helper.absoluteVec(new Vec3(3.5, 4, 3.5));
        spit.setPos(from.x, from.y, from.z);
        spit.shoot(0.0, -1.0, 0.0, 1.0F, 0.0F);
        level.addFreshEntity(spit);
        helper.succeedWhen(() -> helper.assertTrue(near.hasEffect(RareBeastItems.WARPED_INFECTION), "o cuspe não infectou o aldeão ao lado"));
    }

    /** Ferido algumas vezes, o rei cogumelo para e cospe, trocando a textura enquanto cospe. */
    @GameTest(maxTicks = 300)
    public void kingSpitsWhenHurt(GameTestHelper helper) {
        floor(helper, 0, 0, 7, 7);
        ServerLevel level = helper.getLevel();
        Creature king = helper.spawn(Kind.byId("crimson_mushlin_king").type(), new Vec3(1.5, 2, 1.5));
        king.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Villager victim = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(6.5, 2, 6.5));
        king.setTarget(victim);
        boolean[] shooting = {false};
        helper.onEachTick(() -> {
            if (king.getSkin() == 1) shooting[0] = true;
            // cada golpe tem uma chance em sete: são golpes bastantes para o azar não contar
            if (!shooting[0] && level.getGameTime() % 2 == 0) {
                king.setHealth(king.getMaxHealth());
                king.damageCooldownTime = 0;
                king.hurtServer(level, level.damageSources().generic(), 1.0F);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(shooting[0], "o rei não cuspiu");
            helper.assertTrue(victim.hasEffect(RareBeastItems.INFECTION), "o cuspe não infectou o alvo");
        });
    }

    /** A Sombra domada do ovo, sem dono, não caça o jogador; a do chocalho atira a bola sem Escuridão. */
    @GameTest(maxTicks = 120)
    public void tamedShadowFromAnEggLeavesPlayersAlone(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature shadow = helper.spawn(Kind.byId("tamed_shadow").type(), new Vec3(2.5, 3, 2.5));
        ServerPlayer player = survivor(helper, 4.5, 2, 4.5);
        helper.assertTrue(Kind.byId("tamed_shadow").ball == BeastBall.Type.TAMED_HAUNT, "a Sombra domada atira a bola com Escuridão");
        Creature wild = helper.spawn(Kind.byId("shadow").type(), new Vec3(1.5, 3, 5.5));
        helper.runAfterDelay(100, () -> {
            boolean wildHunts = wild.getTarget() == player;
            Entity tamedTarget = shadow.getTarget();
            helper.getLevel().getServer().getPlayerList().remove(player);
            helper.assertTrue(wildHunts, "a Sombra selvagem não caçou o jogador: o teste não vale");
            // a bola da selvagem pode acertá-la no caminho, e aí ela revida
            helper.assertTrue(tamedTarget != player, "a Sombra domada do ovo caçou " + tamedTarget);
            helper.succeed();
        });
    }

    /** A trouxa de esporos salva da morte (6 de vida), some e infecta quem está perto. */
    @GameTest
    public void sporeBundleCheatsDeathAndInfects(GameTestHelper helper) {
        floor(helper, 0, 0, 4, 4);
        ServerLevel level = helper.getLevel();
        Zombie zombie = (Zombie) helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 2, 1.5));
        Villager near = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(3.5, 2, 1.5));
        zombie.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(RareBeastItems.SPORE_BUNDLE));
        zombie.hurtServer(level, level.damageSources().generic(), 1000.0F);
        helper.assertTrue(zombie.isAlive() && zombie.getHealth() == 6.0F, "a trouxa não salvou: vida " + zombie.getHealth());
        helper.assertTrue(zombie.getOffhandItem().isEmpty(), "a trouxa não foi gasta");
        helper.assertTrue(zombie.hasEffect(RareBeastItems.ANTIDOTE) && !zombie.hasEffect(RareBeastItems.INFECTION), "quem usou a trouxa ficou sem antídoto");
        helper.assertTrue(near.hasEffect(RareBeastItems.INFECTION), "a trouxa não infectou o aldeão ao lado");
        helper.succeed();
    }

    /** Quem morre com a pena de fênix na mão volta com o inventário e a experiência, sem a pena e sem soltar nada. */
    @GameTest
    public void phoenixFeatherKeepsTheInventory(GameTestHelper helper) {
        floor(helper, 0, 0, 4, 4);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = survivor(helper, 2.5, 2, 2.5);
        ServerPlayer reborn = null;
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RareBeastItems.PHOENIX_FEATHER));
            player.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 7));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(LuminousItems.YETI_HORN));
            player.experienceLevel = 10;
            player.hurtServer(level, level.damageSources().genericKill(), 1000.0F);
            helper.assertTrue(player.isDeadOrDying(), "o jogador não morreu");
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, own(helper)).isEmpty(), "a morte soltou itens");
            reborn = level.getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
            helper.assertTrue(reborn.getInventory().getItem(5).is(Items.DIAMOND) && reborn.getInventory().getItem(5).getCount() == 7, "os diamantes não voltaram");
            helper.assertTrue(reborn.getOffhandItem().is(LuminousItems.YETI_HORN), "a mão secundária não voltou");
            helper.assertFalse(reborn.getInventory().contains(new ItemStack(RareBeastItems.PHOENIX_FEATHER)), "a pena não foi gasta");
            helper.assertTrue(reborn.experienceLevel == 10, "a experiência não voltou: nível " + reborn.experienceLevel);
        } finally {
            level.getServer().getPlayerList().remove(reborn != null ? reborn : player);
        }
        helper.succeed();
    }

    /** Sem a pena, a morte solta o inventário, como sempre. */
    @GameTest
    public void withoutTheFeatherDeathDropsItems(GameTestHelper helper) {
        floor(helper, 0, 0, 4, 4);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = survivor(helper, 2.5, 2, 2.5);
        try {
            player.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 7));
            player.hurtServer(level, level.damageSources().genericKill(), 1000.0F);
            helper.assertFalse(level.getEntitiesOfClass(ItemEntity.class, area(helper), e -> e.getItem().is(Items.DIAMOND)).isEmpty(), "sem a pena, os diamantes não caíram");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** Quebrado por um jogador de sobrevivência, o ovo choca a fera adulta; com Toque Suave, solta o ovo; no criativo, nada. */
    @GameTest
    public void eggsHatchUnlessSilkTouched(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = survivor(helper, 3.5, 2, 3.5);
        try {
            int column = 0;
            for (var entry : ModBlocks.EGGS.entrySet()) {
                BlockPos pos = new BlockPos(1 + column++, 2, 1);
                helper.setBlock(pos, entry.getValue());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_PICKAXE));
                helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(pos)), "não deu para quebrar o ovo de " + entry.getKey());
                String id = entry.getKey();
                helper.assertTrue(level.getEntitiesOfClass(Creature.class, own(helper), c -> c.kind().id.equals(id)).size() == 1, "o ovo não chocou " + id);
            }
            ItemStack silk = new ItemStack(Items.STONE_PICKAXE);
            silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, silk);
            BlockPos pos = new BlockPos(1, 2, 4);
            helper.setBlock(pos, ModBlocks.EGGS.get("phoenix"));
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(pos)), "não deu para quebrar o ovo com Toque Suave");
            helper.assertTrue(level.getEntitiesOfClass(Creature.class, own(helper), c -> c.kind().id.equals("phoenix")).size() == 1, "com Toque Suave, o ovo chocou");
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, own(helper), e -> e.getItem().is(ModBlocks.EGGS.get("phoenix").asItem())).size() == 1,
                    "com Toque Suave, o ovo não caiu");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** Cada ninho está nos biomas do original e põe o molde com o ovo (aqui, sem a chance, para o teste não depender da sorte). */
    @GameTest
    public void nestsGrowInTheirBiomesWithTheirEggs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var placed = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        Object[][] nests = {{"phoenix_nest", Biomes.BADLANDS, "phoenix"}, {"wind_phoenix_nest", Biomes.JAGGED_PEAKS, "wind_phoenix"},
                {"sea_viper_egg", Biomes.COLD_OCEAN, "sea_viper"}, {"coral_sea_viper_egg", Biomes.WARM_OCEAN, "coral_sea_viper"}};
        for (Object[] nest : nests) {
            String id = (String) nest[0];
            var feature = placed.getOrThrow(ResourceKey.create(Registries.PLACED_FEATURE, MysticalCreatures.id(id)));
            @SuppressWarnings("unchecked")
            var biome = biomes.getOrThrow((ResourceKey<net.minecraft.world.level.biome.Biome>) nest[1]);
            helper.assertTrue(biome.value().getGenerationSettings().hasFeature(feature.value()), id + " não está no bioma " + nest[1]);
            helper.assertFalse(biomes.getOrThrow(Biomes.PLAINS).value().getGenerationSettings().hasFeature(feature.value()), id + " está nas planícies");
            NestFeature config = (NestFeature) feature.value().feature().value();
            NestFeature sure = new NestFeature(config.template(), config.offset(), 1.0F, Integer.MIN_VALUE, config.randomTurn());
            BlockPos origin = helper.absolutePos(new BlockPos(4, 2, 4));
            helper.assertTrue(sure.place(level, level.getChunkSource().getGenerator(), level.getRandom(), origin), id + " não pôs o molde");
            EggBlock egg = ModBlocks.EGGS.get((String) nest[2]);
            boolean found = BlockPos.betweenClosedStream(origin.offset(-4, -2, -4), origin.offset(4, 2, 4)).anyMatch(p -> level.getBlockState(p).is(egg));
            helper.assertTrue(found, id + " não tem o ovo de " + nest[2]);
            // limpa para o próximo molde
            BlockPos.betweenClosed(origin.offset(-4, -2, -4), origin.offset(4, 2, 4)).forEach(p -> level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2));
        }
        helper.succeed();
    }

    /** A Graça do Golfinho e a Cegueira são do jogo; aqui só garante que o efeito novo existe com o nome certo. */
    @GameTest
    public void rareEffectsAreRegistered(GameTestHelper helper) {
        helper.assertTrue(new MobEffectInstance(RareBeastItems.INFECTION, 20).getDescriptionId().equals("effect.mysticalcreatures.infection"), "a infecção não tem o nome certo");
        helper.assertTrue(new MobEffectInstance(RareBeastItems.ANTIDOTE, 20).getDescriptionId().equals("effect.mysticalcreatures.antidote"), "o antídoto não tem o nome certo");
        helper.succeed();
    }
}
