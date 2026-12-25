package net.mysticalcreatures.entity.alex;

import java.util.Arrays;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O que as criaturas do Alex's Mobs contam ao desenho além do que as outras contam. */
public final class AlexLook {
    /** Os pedaços do corpo de quem é uma fila deles, com o lugar medido a partir da cabeça. */
    public static final class Links {
        public static final int MOST = 48;
        public final float[] x = new float[MOST], y = new float[MOST], z = new float[MOST], yaw = new float[MOST], pitch = new float[MOST], roll = new float[MOST], size = new float[MOST], glow = new float[MOST];
        public final boolean[] tail = new boolean[MOST], hurt = new boolean[MOST];
        public int count;
    }

    public final Links links = new Links();
    /** Quanto sangue o mosquito já bebeu, ou quantas almas o abutre já tomou. */
    public int store;
    /** Quanto a cabeça do verme está torcida, em graus. */
    public float roll;
    /** O pescoço do laviatã: a altura da cabeça, de −3 a 3, e o giro dela em graus. */
    public float headHeight, headYaw;
    public boolean obsidian, gear, helmet;
    /** O vidente: quanto cada mão já se fechou e já golpeou, quanto já se vê dele, e o que ele larga para trás quando anda. */
    public final float[] clasp = new float[4], strike = new float[4];
    public float opacity = 1.0F, emerge, armYaw;
    /** De 0 a 1, quanto do disparo já passou; negativo = não atira. */
    public float laser = -1.0F;
    public Vec3 arms = Vec3.ZERO, hands = Vec3.ZERO, chest = Vec3.ZERO, waist = Vec3.ZERO, shake = Vec3.ZERO;
    public @Nullable Vec3 ghost;
    /** De onde a onde vai o raio, ou as rédeas, a partir dos pés dela. */
    public @Nullable Vec3 from, to;
    /** O filhote que o cavaleiro de basalto tem na atiradeira. */
    public boolean loaded;
    /** Quanto o corpo embica, em graus, conforme sobe ou desce. */
    public float dip;
    /** Para onde o olho de quem vigia está virado, em radianos: o giro e a altura. */
    public float eyeYaw, eyePitch;
    /** O quanto o mimicubo está achatado, a que distância está o que a língua ou os braços alcançam, e o golpe do momento. */
    public float squish, reach, swing;
    /** Quanto falta para o item que acabou de copiar parar de girar: o elmo, a mão direita e a esquerda. */
    public final float[] swap = new float[3];
    /** Os cogumelos do mungo nascem na outra ordem, e a cabeleira do murmur que fica para trás quando a cabeça voa. */
    public boolean other;
    public Vec3 hair = Vec3.ZERO;
    /** O elmo que o mimicubo copiou. */
    public ItemStack hat = ItemStack.EMPTY;

    public void reset() {
        this.links.count = 0;
        this.store = 0;
        this.roll = this.headHeight = this.headYaw = this.emerge = this.armYaw = 0.0F;
        this.dip = this.eyeYaw = this.eyePitch = this.squish = this.reach = this.swing = 0.0F;
        this.obsidian = this.gear = this.helmet = this.loaded = this.other = false;
        this.hair = Vec3.ZERO;
        this.hat = ItemStack.EMPTY;
        Arrays.fill(this.swap, 0.0F);
        Arrays.fill(this.clasp, 0.0F);
        Arrays.fill(this.strike, 0.0F);
        this.opacity = 1.0F;
        this.laser = -1.0F;
        this.arms = this.hands = this.chest = this.waist = this.shake = Vec3.ZERO;
        this.ghost = this.from = this.to = null;
    }
}
