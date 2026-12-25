package net.mysticalcreatures.entity.saint;

import java.util.Arrays;

import org.jspecify.annotations.Nullable;

import net.minecraft.world.phys.Vec3;

/** O que o desenho dos dragões do Saint's Dragons precisa saber: o peso de cada pose, o sexo, o brilho e o que sai da boca. */
public final class SaintLook {
    public final float[] poses = new float[SaintPose.COUNT];
    public Breed breed = Breed.RAEVYX;
    public boolean female, glowing, closed, mound, armed;
    /** As criaturas pequenas têm uma pose só por vez, e a de antes que se desfaz; nada = é dragão, e valem os pesos. */
    public @Nullable String role, before;
    public float blend, roleSeconds;
    /** A pose que cobre só parte do corpo, por cima da de fundo; nada = nenhuma. */
    public @Nullable String over;
    /** Uma segunda, noutra parte do corpo: os braços de quem carrega um bloco. */
    public @Nullable String also;
    /** O raio, da boca até onde acerta, a partir dos pés; nada = não há. */
    public @Nullable Vec3 beamFrom, beamTo;

    public void reset() {
        Arrays.fill(this.poses, 0.0F);
        this.breed = Breed.RAEVYX;
        this.female = this.glowing = this.closed = this.mound = this.armed = false;
        this.role = this.before = this.over = this.also = null;
        this.blend = 1.0F;
        this.roleSeconds = 0.0F;
        this.beamFrom = this.beamTo = null;
    }
}
