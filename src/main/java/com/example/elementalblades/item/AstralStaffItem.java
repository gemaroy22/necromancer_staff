package com.example.elementalblades.item;

import com.example.elementalblades.util.Arcane;
import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Астральный посох: Звездопад, Остановка времени, Созвездие.
 * Космическая магия: падающие звёзды, замедление времени и пентаграмма из звёзд.
 */
public class AstralStaffItem extends ElementalSwordItem {
    private static final int COLOR = 0xFF7AE0;

    public AstralStaffItem(Properties properties) {
        super(properties, 2, -2.7F, COLOR, new int[] {150, 340, 480});
    }

    // ------------------------------------------------------------------ 1. Звездопад

    /** Звездопад: в точке прицела одна за другой падают семь звёзд, каждая взрывается и бьёт врагов. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        final Vec3 target = Arcane.ground(level, Fx.rayTarget(player, 22.0));

        Fx.sound(level, target, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 0.7F);
        Fx.sound(level, target, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.4F, 0.8F);
        Fx.screenFx(level, target, 22.0, 0.6F, 8, Fx.argb(40, 255, 122, 224), 6);

        // 3D: печать с иероглифом 星 на земле и звёздное небо над ней
        Arcane.groundSeal(level, target, 5.4F, COLOR, Arcane.GLYPH_ASTRAL, Arcane.STAR, 34);
        Arcane.skySeal(level, target, 12.0F, 5.0F, COLOR, 30);
        Arcane.ring(level, target, 1.0F, 12.0F, COLOR, 8);

        for (int k = 0; k < 7; k++) {
            final double a = level.random.nextDouble() * Math.PI * 2.0;
            final double d = Math.sqrt(level.random.nextDouble()) * 4.2;
            final Vec3 pos = Arcane.ground(level, target.add(Math.cos(a) * d, 0.0, Math.sin(a) * d));
            TaskScheduler.schedule(2 + k * 3, () -> fall(level, player, pos));
        }
        return true;
    }

    /** Одна падающая звезда: светящийся шар летит с высоты и взрывается. */
    private static void fall(ServerLevel level, Player player, Vec3 pos) {
        final Vec3 from = pos.add((level.random.nextDouble() - 0.5) * 3.0, 16.0, (level.random.nextDouble() - 0.5) * 3.0);
        final Vec3 hit = pos.add(0.0, 0.7, 0.0);
        Arcane.ring(level, pos, 0.6F, 3.6F, COLOR, 10);   // предупреждение на земле
        Fx.line(level, ParticleTypes.END_ROD, from, hit, 1.0);
        Fx.sound(level, pos, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.2F);

        final Quaternionf[] rots = {
                new Quaternionf(),
                new Quaternionf().rotateX((float) Math.toRadians(90.0)),
                new Quaternionf().rotateZ((float) Math.toRadians(90.0))};
        final List<Visual> parts = new ArrayList<>();
        for (Quaternionf q : rots) {
            Visual v = Visual.sprite(level, Arcane.ORB, COLOR, from, new Vector3f(2.4F, 1.0F, 2.4F), q);
            v.animateTo(hit, new Vector3f(2.4F, 1.0F, 2.4F), q, 10);
            parts.add(v);
        }
        Visual core = Visual.billboard(level, Arcane.FLARE, Arcane.light(COLOR), from, new Vector3f(2.2F, 2.2F, 1.0F), new Quaternionf());
        core.animateTo(hit, new Vector3f(2.2F, 2.2F, 1.0F), new Quaternionf(), 10);
        parts.add(core);

        TaskScheduler.schedule(10, () -> {
            for (Visual v : parts) {
                v.shrinkAndRemove(3);
            }
            Fx.sound(level, pos, SoundEvents.GENERIC_EXPLODE, 0.8F, 1.8F);
            Fx.sound(level, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2F, 0.9F);
            Fx.shake(level, pos, 12.0, 0.5F, 5);
            Fx.burst(level, ParticleTypes.END_ROD, pos.add(0.0, 0.8, 0.0), 18, 0.25);
            Fx.particles(level, ParticleTypes.FIREWORK, pos.add(0.0, 0.8, 0.0), 12, 0.5, 0.05);
            Arcane.impact(level, pos, 5.8F, COLOR);
            Arcane.pillar(level, pos, 14.0F, 1.6F, COLOR, 8);
            Arcane.crystalBurst(level, pos, 3, 0.6F, 1.8F, 0.8F, 1.8F, COLOR, 16);
            for (LivingEntity e : Fx.enemiesAround(level, player, pos.add(0.0, 1.0, 0.0), 2.6)) {
                Fx.magic(player, e, 6.0F);
                Fx.launch(e, new Vec3(0.0, 0.55, 0.0));
            }
        });
    }

    // ------------------------------------------------------------------ 2. Остановка времени

    /** Остановка времени: 4 секунды враги вокруг почти замирают, а ты двигаешься быстрее; в конце время «догоняет». */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final int duration = 80;
        final double radius = 9.0;
        final Vec3 center = player.position();
        final Vec3 look = player.getLookAngle();
        Vec3 flatRaw = new Vec3(look.x, 0.0, look.z).normalize();
        final Vec3 flat = flatRaw.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flatRaw;

        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, duration + 20, 2));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, duration + 20, 1));
        Fx.sound(level, center, SoundEvents.BEACON_ACTIVATE, 1.4F, 1.6F);
        Fx.sound(level, center, SoundEvents.BELL_BLOCK, 1.6F, 0.6F);
        Fx.sound(level, center, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.5F);
        Fx.screenFx(level, center, 24.0, 1.0F, 12, Fx.argb(60, 255, 122, 224), 10);

        // 3D: часовая печать на земле, звёздное небо и огромные «часы» перед тобой
        Arcane.groundSeal(level, center, 9.6F, COLOR, Arcane.GLYPH_ASTRAL, Arcane.RUNES, duration + 4);
        Arcane.skySeal(level, center, 9.0F, 6.5F, COLOR, duration + 4);
        final Vec3 clock = flat.scale(2.6).add(0.0, 1.6, 0.0);
        Arcane.layer(level, Arcane.RING, COLOR, center, clock, flat, 5.2F, 0.0F, 360.0F, duration);
        Arcane.layer(level, Arcane.STREAKS, Arcane.light(COLOR), center, clock.add(flat.scale(0.02)), flat, 3.6F, 0.0F, -540.0F, duration);
        Arcane.layer(level, Arcane.STAR, COLOR, center, clock.add(flat.scale(0.04)), flat, 1.8F, 0.0F, 720.0F, duration);
        Arcane.impact(level, center, 10.0F, COLOR);
        Arcane.ring(level, center, 1.0F, (float) (radius * 2.0), COLOR, 9);

        TaskScheduler.repeat(duration, 1, i -> {
            if (i % 2 == 0) {
                for (LivingEntity e : Fx.enemiesAround(level, player, center.add(0.0, 1.0, 0.0), radius)) {
                    if (i % 10 == 0) {
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 6));
                        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 25, 4));
                        e.addEffect(new MobEffectInstance(MobEffects.JUMP, 25, 128));
                        e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 25, 0));
                        Fx.particles(level, ParticleTypes.END_ROD, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 6, 0.3, 0.01);
                    }
                    Vec3 m = e.getDeltaMovement();
                    Fx.launch(e, new Vec3(0.0, Math.min(m.y, 0.0), 0.0));
                }
            }
            if (i % 20 == 10) {
                Fx.sound(level, center, SoundEvents.BELL_BLOCK, 1.0F, 1.4F);
                Arcane.ring(level, center, (float) (radius * 2.0), 1.5F, COLOR, 14);   // кольцо сжимается к центру
                for (LivingEntity e : Fx.enemiesAround(level, player, center.add(0.0, 1.0, 0.0), radius)) {
                    Fx.magic(player, e, 2.5F);
                }
            }
            if (i % 4 == 0) {
                Fx.expandingRing(level, ParticleTypes.END_ROD, center.add(0.0, 0.2, 0.0), radius * 0.3, radius, 8, 28);
            }
            if (i == duration - 1) {
                release(level, player, center, radius);
            }
        });
        return true;
    }

    /** Время «догоняет»: накопленный толчок бьёт всех в круге. */
    private static void release(ServerLevel level, Player player, Vec3 center, double radius) {
        Fx.sound(level, center, SoundEvents.GENERIC_EXPLODE, 1.3F, 1.4F);
        Fx.sound(level, center, SoundEvents.BEACON_DEACTIVATE, 1.4F, 1.5F);
        Fx.sound(level, center, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.6F, 0.7F);
        Fx.screenFx(level, center, 26.0, 1.6F, 12, Fx.argb(80, 255, 190, 240), 8);
        Fx.particles(level, ParticleTypes.FIREWORK, center.add(0.0, 1.0, 0.0), 40, 2.5, 0.2);

        Arcane.impact(level, center, 14.0F, COLOR);
        Arcane.pillar(level, center, 13.0F, 4.0F, COLOR, 14);
        Arcane.crystalBurst(level, center, 10, 2.0F, (float) (radius * 0.9), 1.8F, 3.8F, COLOR, 28);
        Arcane.ring(level, center, 2.0F, (float) (radius * 2.4), COLOR, 8);
        Arcane.ring(level, center, 1.0F, (float) (radius * 3.2), Arcane.light(COLOR), 12);
        for (LivingEntity e : Fx.enemiesAround(level, player, center.add(0.0, 1.0, 0.0), radius)) {
            Fx.magic(player, e, 9.0F);
            Fx.launch(e, new Vec3(0.0, 0.9, 0.0));
        }
    }

    // ------------------------------------------------------------------ 3. Созвездие

    /** Созвездие: вокруг точки прицела загораются пять звёзд, соединяются в пентаграмму и взрываются. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final Vec3 target = Arcane.ground(level, Fx.rayTarget(player, 22.0));
        final double ringRadius = 6.0;
        final double radius = 7.5;
        final int detonate = 38;

        Fx.sound(level, target, SoundEvents.BEACON_POWER_SELECT, 1.4F, 1.4F);
        Fx.sound(level, target, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 0.6F);
        Fx.screenFx(level, target, 26.0, 0.8F, 10, Fx.argb(45, 255, 122, 224), 8);

        Arcane.groundSeal(level, target, 8.4F, COLOR, Arcane.GLYPH_ASTRAL, Arcane.STAR, detonate + 8);
        Arcane.skySeal(level, target, 10.0F, 6.0F, COLOR, detonate + 8);
        Arcane.ring(level, target, 1.0F, (float) (radius * 2.0), COLOR, 9);

        final Vec3[] stars = new Vec3[5];
        for (int k = 0; k < 5; k++) {
            double a = k * Math.PI * 2.0 / 5.0 - Math.PI / 2.0;
            stars[k] = target.add(Math.cos(a) * ringRadius, 3.8, Math.sin(a) * ringRadius);
        }
        final List<Visual> beams = new ArrayList<>();

        // звёзды вспыхивают по очереди, затем протягиваются лучи пентаграммы
        for (int k = 0; k < 5; k++) {
            final int kk = k;
            TaskScheduler.schedule(k * 4, () -> {
                Arcane.orb(level, stars[kk], 2.0F, COLOR, detonate - kk * 4 + 4);
                Fx.sound(level, stars[kk], SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.8F + kk * 0.2F);
                Fx.burst(level, ParticleTypes.END_ROD, stars[kk], 10, 0.15);
            });
            TaskScheduler.schedule(k * 4 + 4, () -> {
                Vec3 a = stars[kk];
                Vec3 b = stars[(kk + 2) % 5];
                beams.add(Visual.beam(level, Blocks.PINK_STAINED_GLASS, a, b, 0.2F));
                beams.add(Visual.beam(level, Blocks.WHITE_CONCRETE, a, b, 0.06F));
                Fx.line(level, ParticleTypes.END_ROD, a, b, 0.8);
            });
        }

        // пока созвездие горит, враги внутри замедлены и подсвечены
        TaskScheduler.repeat(detonate / 4, 4, i -> {
            for (LivingEntity e : Fx.enemiesAround(level, player, target.add(0.0, 1.0, 0.0), radius)) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 1));
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20, 0));
            }
        });

        TaskScheduler.schedule(detonate, () -> {
            for (Visual v : beams) {
                v.shrinkAndRemove(4);
            }
            Fx.sound(level, target, SoundEvents.GENERIC_EXPLODE, 1.6F, 1.4F);
            Fx.sound(level, target, SoundEvents.DRAGON_FIREBALL_EXPLODE, 1.4F, 1.5F);
            Fx.sound(level, target, SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0F, 0.6F);
            Fx.screenFx(level, target, 32.0, 2.0F, 14, Fx.argb(90, 255, 190, 240), 8);
            Fx.shake(level, target, 20.0, 1.0F, 8);
            for (Vec3 s : stars) {
                Fx.burst(level, ParticleTypes.END_ROD, s, 14, 0.25);
                Fx.line(level, ParticleTypes.FIREWORK, s, target.add(0.0, 0.5, 0.0), 1.0);
            }
            Fx.particles(level, ParticleTypes.FIREWORK, target.add(0.0, 1.0, 0.0), 60, 2.5, 0.25);

            Arcane.impact(level, target, 16.0F, COLOR);
            Arcane.pillar(level, target, 18.0F, 5.0F, COLOR, 16);
            Arcane.vortex(level, target, 8.0F, 6.0F, COLOR, 22);
            Arcane.crystalBurst(level, target, 12, 1.5F, (float) (radius * 0.9), 2.0F, 4.6F, COLOR, 30);
            Arcane.ring(level, target, 2.0F, (float) (radius * 2.6), COLOR, 9);
            Arcane.ring(level, target, 1.0F, (float) (radius * 3.6), Arcane.light(COLOR), 13);

            for (LivingEntity e : Fx.enemiesAround(level, player, target.add(0.0, 1.0, 0.0), radius)) {
                Fx.magic(player, e, 11.0F);
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                Fx.launch(e, new Vec3(0.0, 1.0, 0.0));
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ пассивки

    @Override
    protected int glyphModel() {
        return Arcane.GLYPH_ASTRAL;
    }

    @Override
    protected ParticleOptions flareMain() {
        return ParticleTypes.END_ROD;
    }

    @Override
    protected ParticleOptions flareAccent() {
        return ParticleTypes.FIREWORK;
    }

    /** Удар: помечает врага звездой (свечение) и слегка замедляет. */
    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0));
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.burst(level, ParticleTypes.END_ROD, c, 14, 0.18);
        Fx.particles(level, ParticleTypes.FIREWORK, c, 8, 0.4, 0.03);
        Fx.sound(level, c, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F, 1.4F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.END_ROD, h.x, h.y + 0.2, h.z, Fx.n(1), 0.2, 0.25, 0.2, 0.01);
        if (level.random.nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.ENCHANT, h.x, h.y + 0.3, h.z, Fx.n(2), 0.3, 0.3, 0.3, 0.3);
        }
    }

    /** В руке: Замедленное падение. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false, true));
    }
}
