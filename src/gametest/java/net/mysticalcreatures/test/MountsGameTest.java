package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.MountCreature;
import net.mysticalcreatures.entity.MountMenu;

/**
 * A fatia 9, as montarias do Mythic Mounts: domar pelo item, com chance; sela e armadura de cavalo nos lugares do jogo
 * (só domada e adulta); o baú com o menu do original, que a tesoura tira; os comandos do graveto; o filhote do mesmo
 * dono e a versão mini; vida, velocidade e pulo sorteados; o que se grava; a conta do voo e do nado montados; e o que
 * cada uma tem de próprio (o pesadelo na lava e sem Wither, a acencia na neve, a nudibrânquia que cura, a rajada do
 * dragão, as cores da colelytra).
 */
public class MountsGameTest {
    /** Um lote só para as montarias: o dragão empurra tudo a 10 blocos, e as bravas atacam o jogador de mentira. */
    private static final String MOUNTS = "mysticalcreatures:mounts";

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
    }

    /** Parada (sem metas), para a prova não depender do passeio. */
    private static MountCreature still(GameTestHelper helper, String id, double x, double z) {
        return (MountCreature) helper.spawnWithNoFreeWill(Kind.byId(id).type(), new Vec3(x, 2, z));
    }

    /** Nascida como no mundo: passa pelo sorteio de vida, velocidade, pulo e, na colelytra, das cores. */
    private static MountCreature born(GameTestHelper helper, String id, double x, double z) {
        return (MountCreature) helper.spawn(Kind.byId(id).type(), x, 2, z, EntitySpawnReason.MOB_SUMMONED);
    }

    private static ServerPlayer player(GameTestHelper helper, double x, double z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(helper.absoluteVec(new Vec3(x, 2, z)));
        return player;
    }

    /** O clique como o jogo faz: primeiro a criatura, depois o item da mão (a sela e a armadura entram por ele). */
    private static void click(MountCreature mount, Player player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.interactOn(mount, InteractionHand.MAIN_HAND, Vec3.ZERO);
    }

    private static void tame(MountCreature mount, ServerPlayer player) {
        mount.tame(player);
        mount.setOrderedToSit(false);
        mount.setInSittingPose(false);
    }

    private static AABB area(GameTestHelper helper) {
        return new AABB(Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)), Vec3.atCenterOf(helper.absolutePos(new BlockPos(6, 5, 6)))).inflate(1.5);
    }

    private static void finish(GameTestHelper helper) {
        for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2.0), entity -> !(entity instanceof Player))) {
            entity.discard();
        }
        helper.succeed();
    }

    private static void succeedWhen(GameTestHelper helper, Runnable check) {
        helper.succeedWhen(() -> {
            check.run();
            for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2.0), entity -> !(entity instanceof Player))) {
                entity.discard();
            }
        });
    }

    private static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static MountCreature reload(ServerLevel level, MountCreature mount) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        mount.saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        MountCreature copy = (MountCreature) mount.kind().type().create(level, EntitySpawnReason.LOAD);
        copy.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        return copy;
    }

    /** Só o item de domar conta; cada tentativa gasta um, e quando pega ela fica do jogador, sentada. */
    @GameTest(environment = MOUNTS)
    public void tameWithItem(GameTestHelper helper) {
        floor(helper);
        MountCreature griffon = still(helper, "griffon", 3.5, 3.5);
        ServerPlayer player = player(helper, 1.5, 1.5);
        try {
            click(griffon, player, new ItemStack(Items.BEEF));
            helper.assertFalse(griffon.isTame(), "a carne de vaca domou o grifo");
            int tries = 0;
            while (!griffon.isTame() && tries < 400) {
                click(griffon, player, new ItemStack(Items.RABBIT));
                tries++;
            }
            helper.assertTrue(griffon.isTame() && griffon.isOwnedBy(player), "400 coelhos e o grifo não foi domado");
            helper.assertTrue(griffon.isInSittingPose(), "domado, ele não sentou");
        } finally {
            remove(helper, player);
        }
        finish(helper);
    }

    /** A sela e a armadura de cavalo entram pelo clique, só na domada e adulta; com sela ela leva e obedece. */
    @GameTest(environment = MOUNTS, maxTicks = 20)
    public void saddleArmorAndRide(GameTestHelper helper) {
        floor(helper);
        MountCreature wolf = still(helper, "dire_wolf", 3.5, 3.5);
        ServerPlayer player = player(helper, 1.5, 1.5);
        double armor = wolf.getAttributeValue(Attributes.ARMOR);
        try {
            helper.assertFalse(wolf.isEquippableInSlot(new ItemStack(Items.SADDLE), EquipmentSlot.SADDLE), "a selvagem aceita sela");
            tame(wolf, player);
            wolf.setAge(MountCreature.BABY_AGE);
            helper.assertFalse(wolf.isEquippableInSlot(new ItemStack(Items.SADDLE), EquipmentSlot.SADDLE), "o filhote aceita sela");
            wolf.setAge(0);
            click(wolf, player, new ItemStack(Items.SADDLE));
            helper.assertTrue(wolf.isSaddled(), "a sela não entrou");
            click(wolf, player, ItemStack.EMPTY);
            helper.assertTrue(player.getVehicle() == wolf && wolf.getControllingPassenger() == player, "não montou com a sela");
            player.stopRiding();
            click(wolf, player, new ItemStack(Items.IRON_HORSE_ARMOR));
            helper.assertTrue(wolf.isWearingBodyArmor(), "a armadura de cavalo não entrou");
        } finally {
            remove(helper, player);
        }
        // a proteção entra no tick seguinte, quando o jogo aplica o equipamento
        succeedWhen(helper, () -> helper.assertTrue(wolf.getAttributeValue(Attributes.ARMOR) > armor, "a armadura não protege"));
    }

    /** Sem sela qualquer um monta, mas ninguém guia; a mini só leva quem é baixo. */
    @GameTest(environment = MOUNTS)
    public void rideWithoutSaddle(GameTestHelper helper) {
        floor(helper);
        MountCreature wolf = still(helper, "dire_wolf", 3.5, 3.5);
        ServerPlayer player = player(helper, 1.5, 1.5);
        try {
            tame(wolf, player);
            click(wolf, player, ItemStack.EMPTY);
            helper.assertTrue(player.getVehicle() == wolf, "não montou");
            helper.assertTrue(wolf.getControllingPassenger() == null, "sem sela, o jogador guia");
            player.stopRiding();
            wolf.setMini(true);
            click(wolf, player, ItemStack.EMPTY);
            helper.assertTrue(player.getVehicle() == null, "a mini levou um jogador alto");
        } finally {
            remove(helper, player);
        }
        finish(helper);
    }

    /** O baú entra pelo clique; agachado, o 1º clique é carinho e o 2º abre o menu do original; a tesoura tira o baú. */
    @GameTest(environment = MOUNTS)
    public void chestMenuAndShears(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        MountCreature griffon = still(helper, "griffon", 3.5, 3.5);
        ServerPlayer player = player(helper, 2.5, 2.5);
        try {
            tame(griffon, player);
            click(griffon, player, new ItemStack(Items.CHEST));
            helper.assertTrue(griffon.hasChest(), "o baú não entrou");
            player.setShiftKeyDown(true);
            click(griffon, player, ItemStack.EMPTY);
            helper.assertFalse(player.containerMenu instanceof MountMenu, "o primeiro clique agachado abriu o menu");
            click(griffon, player, ItemStack.EMPTY);
            helper.assertTrue(player.containerMenu instanceof MountMenu, "o segundo clique agachado não abriu o menu");
            MountMenu menu = (MountMenu) player.containerMenu;
            helper.assertTrue(menu.slots.size() == 2 + 12 + 36, "o grifo não tem 4 colunas de baú: " + menu.slots.size());
            helper.assertTrue(menu.getSlot(0).mayPlace(new ItemStack(Items.SADDLE)), "o espaço da sela não aceita sela");
            helper.assertFalse(menu.getSlot(0).mayPlace(new ItemStack(Items.DIRT)), "o espaço da sela aceita terra");
            helper.assertTrue(menu.getSlot(1).mayPlace(new ItemStack(Items.GOLDEN_HORSE_ARMOR)), "o espaço da armadura não aceita armadura de cavalo");
            griffon.chest().setItem(5, new ItemStack(Items.EMERALD, 3));
            menu.quickMoveStack(player, 2 + 5);
            helper.assertTrue(griffon.chest().getItem(5).isEmpty() && player.getInventory().countItem(Items.EMERALD) == 3, "o atalho não tirou do baú");
            player.closeContainer();
            player.setShiftKeyDown(false);
            griffon.chest().setItem(0, new ItemStack(Items.DIAMOND, 2));
            click(griffon, player, new ItemStack(Items.SHEARS));
            helper.assertFalse(griffon.hasChest(), "a tesoura não tirou o baú");
        } finally {
            remove(helper, player);
        }
        succeedWhen(helper, () -> {
            helper.assertFalse(level.getEntitiesOfClass(ItemEntity.class, area(helper), item -> item.getItem().is(Items.DIAMOND) && item.getItem().getCount() == 2).isEmpty(), "o que estava no baú não caiu");
            helper.assertFalse(level.getEntitiesOfClass(ItemEntity.class, area(helper), item -> item.getItem().is(Items.CHEST)).isEmpty(), "o baú não caiu");
        });
    }

    /** Sem baú o menu só tem sela e armadura; a archelon, de 10 colunas, abre as 6 fileiras de 9. */
    @GameTest(environment = MOUNTS)
    public void menuSizes(GameTestHelper helper) {
        floor(helper);
        MountCreature dragon = still(helper, "ground_lizard", 1.5, 1.5);
        MountCreature archelon = still(helper, "archelon", 4.5, 4.5);
        ServerPlayer player = player(helper, 3.5, 3.5);
        try {
            tame(dragon, player);
            tame(archelon, player);
            dragon.openCustomInventoryScreen(player);
            helper.assertTrue(player.containerMenu instanceof MountMenu menu && menu.slots.size() == 2 + 36, "sem baú, o menu não tem só sela e armadura");
            player.closeContainer();
            dragon.setChest(true);
            dragon.openCustomInventoryScreen(player);
            helper.assertTrue(player.containerMenu instanceof MountMenu menu && menu.slots.size() == 2 + 27 + 36, "a geckotoa não tem 9 colunas");
            player.closeContainer();
            archelon.setChest(true);
            archelon.openCustomInventoryScreen(player);
            helper.assertTrue(player.containerMenu instanceof MountMenu menu && menu.slots.size() == 2 + 54 + 36 && menu.columns() == 10, "a archelon não abre 54 espaços");
            player.closeContainer();
        } finally {
            remove(helper, player);
        }
        finish(helper);
    }

    /** O graveto do dono: seguir, sentar, vagar; o de outro jogador só senta e levanta. */
    @GameTest(environment = MOUNTS)
    public void stickCommands(GameTestHelper helper) {
        floor(helper);
        MountCreature wolf = still(helper, "dire_wolf", 3.5, 3.5);
        ServerPlayer owner = player(helper, 1.5, 1.5);
        ServerPlayer other = player(helper, 5.5, 5.5);
        try {
            tame(wolf, owner);
            click(wolf, owner, new ItemStack(Items.STICK));
            helper.assertTrue(wolf.isFollowing() && !wolf.isInSittingPose(), "o primeiro graveto não mandou seguir");
            click(wolf, owner, new ItemStack(Items.STICK));
            helper.assertTrue(!wolf.isFollowing() && wolf.isOrderedToSit() && wolf.isInSittingPose(), "o segundo graveto não mandou sentar");
            click(wolf, owner, new ItemStack(Items.STICK));
            helper.assertTrue(!wolf.isFollowing() && !wolf.isOrderedToSit() && !wolf.isInSittingPose(), "o terceiro graveto não mandou vagar");
            click(wolf, other, new ItemStack(Items.STICK));
            helper.assertTrue(!wolf.isFollowing() && wolf.isOrderedToSit(), "o graveto de outro não fez sentar");
            click(wolf, other, new ItemStack(Items.STICK));
            helper.assertTrue(!wolf.isFollowing() && !wolf.isOrderedToSit(), "o graveto de outro não fez levantar");
        } finally {
            remove(helper, owner);
            remove(helper, other);
        }
        finish(helper);
    }

    /** Duas domadas de vida cheia, no amor, se acham: nasce um filhote do mesmo dono, pequeno e sem baú. */
    @GameTest(environment = MOUNTS, maxTicks = 400)
    public void breeding(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        MountCreature a = (MountCreature) helper.spawn(Kind.byId("dire_wolf").type(), new Vec3(2.5, 2, 3.5));
        MountCreature b = (MountCreature) helper.spawn(Kind.byId("dire_wolf").type(), new Vec3(4.5, 2, 3.5));
        ServerPlayer player = player(helper, 3.5, 1.5);
        java.util.UUID owner = player.getUUID();
        try {
            for (MountCreature wolf : List.of(a, b)) {
                tame(wolf, player);
                wolf.setChest(true);
                click(wolf, player, new ItemStack(Items.BEEF));
                helper.assertTrue(wolf.isInLove(), "a carne não deixou o lobo no amor");
            }
        } finally {
            remove(helper, player);
        }
        succeedWhen(helper, () -> {
            List<MountCreature> babies = level.getEntitiesOfClass(MountCreature.class, area(helper), MountCreature::isBaby);
            helper.assertFalse(babies.isEmpty(), "não nasceu filhote");
            MountCreature baby = babies.getFirst();
            helper.assertTrue(baby.isTame() && baby.getOwnerReference() != null && baby.getOwnerReference().getUUID().equals(owner), "o filhote não é do dono");
            helper.assertFalse(baby.hasChest(), "o filhote nasceu com baú");
            helper.assertTrue(Math.abs(baby.getScale() - 0.4F) < 0.01F, "o filhote não tem 40% do tamanho: " + baby.getScale());
            helper.assertFalse(a.isInLove() || b.isInLove(), "os pais seguem no amor");
        });
    }

    /** Fungo distorcido deixa o filhote mini (75% do tamanho de filhote ao crescer); o carmesim desfaz. */
    @GameTest(environment = MOUNTS)
    public void babyAndMini(GameTestHelper helper) {
        floor(helper);
        MountCreature wolf = still(helper, "dire_wolf", 3.5, 3.5);
        ServerPlayer player = player(helper, 1.5, 1.5);
        try {
            tame(wolf, player);
            click(wolf, player, new ItemStack(Items.WARPED_FUNGUS));
            helper.assertFalse(wolf.isMini(), "o fungo deixou um adulto mini");
            wolf.setAge(MountCreature.BABY_AGE);
            click(wolf, player, new ItemStack(Items.WARPED_FUNGUS));
            helper.assertTrue(wolf.isMini(), "o fungo distorcido não deixou o filhote mini");
            wolf.setAge(0);
            helper.assertTrue(Math.abs(wolf.getScale() - 0.3F) < 0.01F, "a mini adulta não tem 30%: " + wolf.getScale());
            wolf.setAge(MountCreature.BABY_AGE);
            click(wolf, player, new ItemStack(Items.CRIMSON_FUNGUS));
            wolf.setAge(0);
            helper.assertTrue(!wolf.isMini() && Math.abs(wolf.getScale() - 1.0F) < 0.01F, "o fungo carmesim não desfez a mini");
        } finally {
            remove(helper, player);
        }
        finish(helper);
    }

    /** Vida, velocidade e pulo sorteados como no original, com o piso de velocidade dele. */
    @GameTest(environment = MOUNTS)
    public void randomStats(GameTestHelper helper) {
        floor(helper);
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            MountCreature griffon = born(helper, "griffon", 1.5 + i % 3 * 2, 1.5 + i / 3 * 3);
            Kind.Mount mount = griffon.mount();
            double health = griffon.getMaxHealth(), speed = griffon.getAttributeValue(Attributes.MOVEMENT_SPEED), jump = griffon.getAttributeValue(Attributes.JUMP_STRENGTH);
            if (health < griffon.kind().health || health > griffon.kind().health + 2 * (mount.healthDie - 1)) errors.add("vida " + health);
            if (speed < mount.minSpeed() - 1.0E-6 || speed > (mount.configSpeed + 0.9) * 0.25 + 1.0E-6) errors.add("velocidade " + speed);
            if (jump < 0.4 * mount.jumpFactor - 1.0E-6 || jump > 1.2 * mount.jumpFactor + 1.0E-6) errors.add("pulo " + jump);
            if (griffon.getHealth() != griffon.getMaxHealth()) errors.add("nasceu ferido");
        }
        if (!errors.isEmpty()) helper.fail(String.join("; ", errors));
        finish(helper);
    }

    /** Baú, o que vai nele, seguir, mini, idade e as cores da colelytra voltam do disco. */
    @GameTest(environment = MOUNTS)
    public void saveAndLoad(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        MountCreature colelytra = still(helper, "colelytra", 3.5, 3.5);
        ServerPlayer player = player(helper, 1.5, 1.5);
        try {
            tame(colelytra, player);
            colelytra.setChest(true);
            colelytra.chest().setItem(4, new ItemStack(Items.GOLD_INGOT, 9));
            colelytra.setFollowing(true);
            colelytra.setAge(-1000);
            colelytra.setMini(true);
            colelytra.setVariant(DyeColor.LIME.getId());
            colelytra.setSpecial(123456);
            MountCreature copy = reload(level, colelytra);
            helper.assertTrue(copy.hasChest() && copy.chest().getItem(4).is(Items.GOLD_INGOT) && copy.chest().getItem(4).getCount() == 9, "o baú não voltou");
            helper.assertTrue(copy.isFollowing() && copy.isMini() && copy.isBaby(), "seguir, mini ou filhote não voltaram");
            helper.assertTrue(copy.getVariant() == DyeColor.LIME.getId() && copy.special() == 123456, "as cores da colelytra não voltaram");
            helper.assertTrue(copy.isTame(), "a dona não voltou");
        } finally {
            remove(helper, player);
        }
        finish(helper);
    }

    /** A conta do voo e do nado montados, pelo olhar do cavaleiro, como no original. */
    @GameTest(environment = MOUNTS)
    public void ridingMath(GameTestHelper helper) {
        // olhando reto e andando: sobe de leve (com a queda lenta, mantém a altura)
        Vec3 level = MountCreature.flightInput(0.0F, 0.0F, 1.0F, 3.0);
        helper.assertTrue(level.y == 0.225 && level.z == 1.0, "olhando reto: " + level);
        // parada no ar, sem andar: não sobe
        helper.assertTrue(MountCreature.flightInput(0.0F, 0.0F, 0.0F, 3.0).y == 0.0, "parada, ela sobe");
        // olhando 30° para cima: sobe pelo ângulo
        Vec3 up = MountCreature.flightInput(-30.0F, 0.0F, 1.0F, 3.0);
        helper.assertTrue(Math.abs(up.y - 1.0) < 1.0E-6 && up.z == 1.0, "30° para cima: " + up);
        // olhando 60° para cima: quase não avança
        Vec3 steep = MountCreature.flightInput(-60.0F, 0.0F, 1.0F, 3.0);
        helper.assertTrue(Math.abs(steep.y - 2.0) < 1.0E-6 && Math.abs(steep.z - 0.1) < 1.0E-6, "60° para cima: " + steep);
        // olhando 60° para baixo: desce, quase sem avançar
        Vec3 dive = MountCreature.flightInput(60.0F, 0.0F, 1.0F, 3.0);
        helper.assertTrue(Math.abs(dive.y + 1.5) < 1.0E-6 && Math.abs(dive.z - 0.1) < 1.0E-6, "60° para baixo: " + dive);
        // nadando: para cima de 10° sobe; para baixo de 20° desce devagar
        helper.assertTrue(MountCreature.swimInput(-45.0F, 0.0F, 1.0F, 20.0).y == 10.0, "nado para cima");
        helper.assertTrue(Math.abs(MountCreature.swimInput(30.0F, 0.0F, 1.0F, 20.0).y + 1.0) < 1.0E-6, "nado para baixo");
        helper.assertTrue(MountCreature.swimInput(0.0F, 0.0F, 1.0F, 20.0).y == 0.0, "nado reto");
        helper.succeed();
    }

    /** Domada no ar volta ao chão quando alguém monta; a selvagem decola com o controle e a navegação de voo. */
    @GameTest(environment = MOUNTS)
    public void takeOffAndMount(GameTestHelper helper) {
        floor(helper);
        MountCreature griffon = still(helper, "griffon", 3.5, 3.5);
        griffon.takeOff();
        helper.assertTrue(griffon.isFlying() && griffon.isNoGravity() && griffon.getNavigation() instanceof FlyingPathNavigation, "a decolagem não trocou para o voo");
        Pig rider = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(3.5, 2, 3.5));
        rider.startRiding(griffon, true, false);
        helper.assertTrue(!griffon.isFlying() && !griffon.isNoGravity() && !(griffon.getNavigation() instanceof FlyingPathNavigation), "montada, ela segue no voo das selvagens");
        finish(helper);
    }

    /** O pesadelo não pega Wither, fica de pé na lava e corre mais na areia das almas. */
    @GameTest(environment = MOUNTS, maxTicks = 40)
    public void nightmare(GameTestHelper helper) {
        floor(helper);
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.SOUL_SOIL);
        MountCreature nightmare = still(helper, "nightmare", 3.5, 3.5);
        MountCreature griffon = still(helper, "griffon", 1.5, 1.5);
        nightmare.addEffect(new MobEffectInstance(MobEffects.WITHER, 200));
        helper.assertFalse(nightmare.hasEffect(MobEffects.WITHER), "o pesadelo pegou Wither");
        helper.assertTrue(nightmare.canStandOnFluid(Fluids.LAVA.defaultFluidState()), "o pesadelo não fica na lava");
        helper.assertFalse(griffon.canStandOnFluid(Fluids.LAVA.defaultFluidState()), "o grifo fica na lava");
        double base = nightmare.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        succeedWhen(helper, () -> helper.assertTrue(nightmare.getAttributeValue(Attributes.MOVEMENT_SPEED) > base + 0.07, "a areia das almas não acelerou o pesadelo"));
    }

    /** A queda da acencia vale 35% (na neve, nada) e ela não congela; a do lobo vale inteira. */
    @GameTest(environment = MOUNTS)
    public void acenciaFall(GameTestHelper helper) {
        floor(helper);
        helper.setBlock(new BlockPos(5, 1, 5), Blocks.SNOW_BLOCK);
        MountCreature acencia = still(helper, "acencia", 1.5, 1.5);
        MountCreature snowy = still(helper, "acencia", 5.5, 5.5);
        MountCreature wolf = still(helper, "dire_wolf", 3.5, 3.5);
        for (MountCreature mount : List.of(acencia, snowy, wolf)) {
            mount.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
            mount.setHealth(100.0F);
            mount.causeFallDamage(20.0, 1.0F, mount.damageSources().fall());
        }
        float acenciaLost = 100.0F - acencia.getHealth(), wolfLost = 100.0F - wolf.getHealth();
        helper.assertTrue(wolfLost > 10.0F && acenciaLost > 0.0F && acenciaLost < wolfLost / 2.0F, "a queda não ficou em 35%: acencia " + acenciaLost + ", lobo " + wolfLost);
        helper.assertTrue(snowy.getHealth() == 100.0F, "a acencia se feriu caindo na neve");
        helper.assertFalse(acencia.canFreeze(), "a acencia congela");
        finish(helper);
    }

    /** A nudibrânquia cura a si e a quem vai montado, 0,5 de vida por segundo. */
    @GameTest(environment = MOUNTS, maxTicks = 60)
    public void nudibranchHeals(GameTestHelper helper) {
        floor(helper);
        MountCreature nudibranch = still(helper, "nudibranch", 3.5, 3.5);
        Pig rider = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(3.5, 2, 3.5));
        rider.startRiding(nudibranch, true, false);
        rider.setHealth(4.0F);
        nudibranch.setHealth(10.0F);
        succeedWhen(helper, () -> {
            helper.assertTrue(rider.getHealth() > 4.0F, "quem vai montado não sarou");
            helper.assertTrue(nudibranch.getHealth() > 10.0F, "a nudibrânquia não sarou");
        });
    }

    /** O dragão em voo empurra quem está em volta para longe. */
    @GameTest(environment = MOUNTS, maxTicks = 60)
    public void dragonGust(GameTestHelper helper) {
        floor(helper);
        MountCreature dragon = still(helper, "dragon", 3.5, 3.5);
        dragon.takeOff();
        Pig pig = helper.spawn(EntityTypes.PIG, new Vec3(5.5, 2, 5.5));
        double start = pig.distanceTo(dragon);
        succeedWhen(helper, () -> helper.assertTrue(pig.distanceTo(dragon) > start + 1.5, "o porco não foi empurrado (" + start + " → " + pig.distanceTo(dragon) + ")"));
    }

    /** A colelytra selvagem nasce vermelha, preta ou amarela, com três camadas válidas; as misturas de corante do original. */
    @GameTest(environment = MOUNTS)
    public void colelytraColors(GameTestHelper helper) {
        floor(helper);
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            MountCreature colelytra = born(helper, "colelytra", 1.5 + i % 3 * 2, 1.5 + i / 3 * 3);
            DyeColor shell = DyeColor.byId(colelytra.getVariant());
            if (shell != DyeColor.RED && shell != DyeColor.BLACK && shell != DyeColor.YELLOW) errors.add("casco " + shell);
            int special = colelytra.special();
            for (int layer = 0; layer < 3; layer++) {
                if (MountCreature.layerColor(special, layer) > 2) errors.add("cor da camada " + layer + " em " + special);
            }
            if (MountCreature.layerPattern(special, 2) == 9) errors.add("topo sem desenho em " + special);
        }
        if (MountCreature.blend(DyeColor.BLUE, DyeColor.WHITE) != DyeColor.LIGHT_BLUE) errors.add("azul e branco");
        if (MountCreature.blend(DyeColor.YELLOW, DyeColor.RED) != DyeColor.ORANGE) errors.add("amarelo e vermelho");
        if (MountCreature.blend(DyeColor.BLUE, null) != null) errors.add("mistura com nada");
        if (MountCreature.dyeOf(new ItemStack(Items.CORNFLOWER)) != DyeColor.BLUE || MountCreature.dyeOf(new ItemStack(Items.DYE.red())) != DyeColor.RED) errors.add("corante dos itens");
        if (!errors.isEmpty()) helper.fail(String.join("; ", errors));
        finish(helper);
    }

    /** Na morte caem a sela, a armadura, o baú e o que ia nele. */
    @GameTest(environment = MOUNTS, maxTicks = 60)
    public void deathDrops(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        MountCreature wolf = still(helper, "dire_wolf", 3.5, 3.5);
        ServerPlayer player = player(helper, 1.5, 1.5);
        try {
            tame(wolf, player);
            click(wolf, player, new ItemStack(Items.SADDLE));
            click(wolf, player, new ItemStack(Items.DIAMOND_HORSE_ARMOR));
            click(wolf, player, new ItemStack(Items.CHEST));
        } finally {
            remove(helper, player);
        }
        wolf.chest().setItem(3, new ItemStack(Items.REDSTONE, 11));
        wolf.kill(level);
        succeedWhen(helper, () -> {
            for (net.minecraft.world.item.Item item : List.of(Items.SADDLE, Items.DIAMOND_HORSE_ARMOR, Items.CHEST, Items.REDSTONE)) {
                helper.assertFalse(level.getEntitiesOfClass(ItemEntity.class, area(helper), drop -> drop.getItem().is(item)).isEmpty(), item + " não caiu");
            }
        });
    }
}
