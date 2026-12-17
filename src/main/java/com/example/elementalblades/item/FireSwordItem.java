package com.example.elementalblades.item;

import com.example.elementalblades.util.Arcane;
import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.ChatFormatting;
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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Меч Огня: ПКМ — Огненная волна, Shift+ПКМ — Метеор. */
public class FireSwordItem extends ElementalSwordItem {
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    public FireSwordItem(Properties properties) {
        super(properties, 0xFF8A1E, 80, 260, 280);
    }

    private static final int COLOR = 0xFF8A1E;

    /** Огненная волна: росчерки пламени и четыре ряда огненных столбов веером расходятся вперёд на ~12 блоков. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        final Vec3 look = player.getLookAngle();
        Vec3 flatRaw = new Vec3(look.x, 0.0, look.z).normalize();
        final Vec3 flat = flatRaw.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flatRaw;
        final Vec3 feet = player.position();
        final Vec3 origin = player.getEyePosition().subtract(0.0, 0.35, 0.0);
        final Set<LivingEntity> hit = new HashSet<>();

        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0));
        Fx.sound(level, feet, SoundEvents.BLAZE_SHOOT, 1.2F, 0.7F);
        Fx.sound(level, feet, SoundEvents.FIRECHARGE_USE, 1.0F, 0.8F);
        Fx.sound(level, feet, SoundEvents.FIRE_AMBIENT, 1.2F, 0.6F);
        Fx.screenFx(level, feet, 16.0, 0.9F, 8, Fx.argb(55, 255, 120, 20), 6);

        // 3D: три вертикальных росчерка пламени летят вперёд
        for (int k = 0; k < 3; k++) {
            final int kk = k;
            TaskScheduler.schedule(1 + k * 2, () -> Arcane.slash(level,
                    feet.add(flat.scale(1.6)).add(0.0, 1.0 + kk * 0.5, 0.0), flat, 10.0F, 5.0F + kk * 1.5F, 90.0F,
                    kk == 1 ? Arcane.light(COLOR) : COLOR));
        }
        // 3D: волна огненных столбов расходится веером рядами
        for (int row = 0; row < 4; row++) {
            final double dist = 3.0 + row * 2.6;
            final int delay = 1 + row * 2;
            for (int k = -2; k <= 2; k++) {
                final Vec3 pos = Arcane.ground(level, feet.add(flat.yRot((float) (k * 0.26)).scale(dist)));
                TaskScheduler.schedule(delay, () -> Arcane.pillar(level, pos, 3.4F, 1.5F, COLOR, 12));
            }
            TaskScheduler.schedule(delay, () -> Arcane.impact(level, Arcane.ground(level, feet.add(flat.scale(dist))), 2.6F, COLOR));
        }
        Arcane.ring(level, feet, 2.0F, 20.0F, COLOR, 8);

        TaskScheduler.repeat(9, 1, i -> {
            if (!player.isAlive()) {
                return;
            }
            double dist = 1.2 + i * 1.0;

            for (int k = -6; k <= 6; k++) {
                Vec3 dir = look.yRot((float) (k * 0.1));
                Vec3 p = origin.add(dir.scale(dist));
                level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, Fx.n(2), 0.08, 0.08, 0.08, 0.02);
                if (k % 2 == 0) {
                    level.sendParticles(ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, Fx.n(1), 0.1, 0.1, 0.1, 0.01);
                }
                if ((k + i) % 4 == 0) {
                    level.sendParticles(ParticleTypes.LAVA, p.x, p.y, p.z, Fx.n(1), 0.1, 0.1, 0.1, 0.0);
                }
            }

            Vec3 center = origin.add(look.scale(dist));
            double radius = 1.3 + dist * 0.3;
            for (LivingEntity e : Fx.enemiesAround(level, player, center, radius)) {
                if (hit.add(e)) {
                    Fx.hit(player, e, 9.0F);
                    e.setSecondsOnFire(6);
                    Fx.launch(e, look.scale(0.9).add(0.0, 0.35, 0.0));
                    Fx.particles(level, ParticleTypes.FLAME, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 25, 0.4, 0.08);
                    Fx.sound(level, e.position(), SoundEvents.FIRECHARGE_USE, 0.7F, 1.1F);
                    Fx.sound(level, e.position(), SoundEvents.LAVA_POP, 0.8F, 1.0F);
                }
            }
        });
        return true;
    }

    /** Метеор: над целью раскрывается небесная печать, глыба падает по огненному столбу и разносит всё вокруг. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final Vec3 target = Fx.rayTarget(player, 32.0);
        final double height = 22.0;
        final int steps = 14;
        final double radius = 5.0;
        final int life = steps + 14;

        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0));
        Fx.sound(level, player.position(), SoundEvents.GHAST_SHOOT, 1.0F, 0.6F);
        Fx.sound(level, target, SoundEvents.BLAZE_SHOOT, 1.2F, 0.5F);
        Fx.sound(level, target, SoundEvents.FIRE_AMBIENT, 1.5F, 0.5F);
        Fx.shake(level, target, 40.0, 0.5F, 14);

        // 3D: печать на земле, печать-небо над целью и сжимающееся предупреждающее кольцо
        Arcane.groundSeal(level, target, 6.0F, COLOR, Arcane.GLYPH_FIRE, Arcane.SEAL, life);
        Arcane.skySeal(level, target, 13.0F, 7.0F, COLOR, life);
        final Visual warn = Visual.sprite(level, Arcane.RING, Arcane.light(COLOR), target.add(0.0, 0.12, 0.0),
                new Vector3f(12.0F, 1.0F, 12.0F), new Quaternionf());
        warn.resize(4.6F, 1.0F, 4.6F, steps - 3);

        // 3D: сам метеор (магма + стекло) и столб огня за ним
        final Vec3 from = target.add(7.0, height, 4.0);
        final Vec3 land = target.add(0.0, 1.6, 0.0);
        final Visual rock = Visual.cube(level, Blocks.MAGMA_BLOCK, from, 3.0F);
        final Visual shell = Visual.cube(level, Blocks.ORANGE_STAINED_GLASS, from, 4.2F);
        rock.animateTo(land, new Vector3f(3.0F, 3.0F, 3.0F), Visual.spin(170.0F, 0.6F, 0.7F, 0.3F), steps - 3);
        shell.animateTo(land, new Vector3f(4.2F, 4.2F, 4.2F), Visual.spin(-170.0F, 0.3F, 0.7F, 0.6F), steps - 3);
        final List<Visual> tail = Arcane.pillar(level, from, 9.0F, 3.4F, COLOR, steps + 8);

        TaskScheduler.repeat(steps, 1, i -> {
            // предупреждающее кольцо на земле
            Fx.ring(level, ParticleTypes.FLAME, target.add(0.0, 0.2, 0.0), radius, 30, 0.0);

            // след метеора
            double t = Math.min(1.0, i / (double) (steps - 3));
            Vec3 m = from.add(land.subtract(from).scale(t));
            for (Visual v : tail) {
                v.setAnchor(m);
            }
            level.sendParticles(ParticleTypes.LAVA, m.x, m.y, m.z, Fx.n(6), 0.5, 0.5, 0.5, 0.0);
            level.sendParticles(ParticleTypes.FLAME, m.x, m.y, m.z, Fx.n(25), 0.6, 0.6, 0.6, 0.05);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, m.x, m.y + 1.0, m.z, Fx.n(8), 0.4, 0.8, 0.4, 0.02);

            if (i == steps - 1) {
                rock.remove();
                shell.remove();
                warn.remove();
                for (Visual v : tail) {
                    v.remove();
                }
                meteorImpact(level, player, target, radius);
            }
        });
        return true;
    }

    private static void meteorImpact(ServerLevel level, Player player, Vec3 center, double radius) {
        Fx.sound(level, center, SoundEvents.GENERIC_EXPLODE, 2.0F, 0.7F);
        Fx.sound(level, center, SoundEvents.DRAGON_FIREBALL_EXPLODE, 1.5F, 0.8F);
        Fx.sound(level, center, SoundEvents.LAVA_EXTINGUISH, 1.5F, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.5, center.z, Fx.n(1), 0.0, 0.0, 0.0, 0.0);
        Fx.particles(level, ParticleTypes.LAVA, center.add(0.0, 0.5, 0.0), 40, 1.5, 0.0);
        Fx.screenFx(level, center, 48.0, 3.0F, 20, Fx.argb(150, 255, 170, 60), 10);

        // 3D: вспышка, столб света, вихрь печатей и огненные кристаллы
        Arcane.impact(level, center, 14.0F, COLOR);
        Arcane.pillar(level, center, 18.0F, 6.0F, COLOR, 16);
        Arcane.vortex(level, center, 8.0F, 5.0F, COLOR, 24);
        Arcane.crystalBurst(level, center, 14, 1.5F, 6.0F, 2.0F, 4.5F, COLOR, 30);
        Arcane.ring(level, center, 2.0F, 32.0F, Arcane.light(COLOR), 10);

        TaskScheduler.repeat(6, 1, i ->
                Fx.ring(level, ParticleTypes.FLAME, center.add(0.0, 0.3, 0.0), 1.0 + i * 0.9, 24 + i * 6, 0.03));

        for (LivingEntity e : Fx.enemiesAround(level, player, center, radius + 0.5)) {
            Fx.hit(player, e, 14.0F);
            e.setSecondsOnFire(8);
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0)); // подсветка целей
            Vec3 away = e.position().subtract(center);
            away = new Vec3(away.x, 0.0, away.z).normalize();
            Fx.launch(e, away.scale(1.0).add(0.0, 0.6, 0.0));
        }
    }

    /**
     * Огненный змей: из печати вылетает змей из магмы с хвостом из восьми звеньев, извивается, самонаводится
     * на ближайшего врага и взрывается при касании (или в конце пути).
     */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final int duration = 48;
        final double speed = 0.7;
        final int segments = 9;
        final Vec3 look = player.getLookAngle();
        final Vec3 dir0 = new Vec3(look.x, look.y * 0.25, look.z).normalize();
        final Vec3 start = player.getEyePosition().add(dir0.scale(1.2)).subtract(0.0, 0.3, 0.0);

        Fx.sound(level, start, SoundEvents.BLAZE_SHOOT, 1.6F, 0.6F);
        Fx.sound(level, start, SoundEvents.ENDER_DRAGON_GROWL, 0.8F, 1.4F);
        Fx.sound(level, start, SoundEvents.FIRECHARGE_USE, 1.4F, 0.7F);
        Fx.screenFx(level, start, 16.0, 0.8F, 8, Fx.argb(60, 255, 140, 40), 6);
        Arcane.groundSeal(level, player.position(), 3.6F, COLOR, Arcane.GLYPH_FIRE, Arcane.STAR, 22);
        Arcane.impact(level, player.position(), 5.0F, COLOR);

        // 3D: голова и хвост из кубов магмы, внутри головы светящийся шар
        final Visual[] seg = new Visual[segments];
        for (int k = 0; k < segments; k++) {
            float size = k == 0 ? 1.15F : 0.95F - k * 0.07F;
            seg[k] = Visual.cube(level, k % 2 == 0 ? Blocks.MAGMA_BLOCK : Blocks.ORANGE_STAINED_GLASS, start, size);
        }
        final List<Visual> glow = new java.util.ArrayList<>(Arcane.orb(level, start, 3.0F, COLOR, duration + 4));

        final List<Vec3> trail = new java.util.ArrayList<>();
        trail.add(start);
        final Vec3[] dir = {dir0};
        final boolean[] done = {false};

        TaskScheduler.repeat(duration, 1, i -> {
            if (done[0]) {
                return;
            }
            Vec3 head = trail.get(trail.size() - 1);

            // самонаведение на ближайшего врага
            LivingEntity target = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity e : Fx.enemiesAround(level, player, head, 14.0)) {
                double d = e.position().distanceToSqr(head);
                if (d < best) {
                    best = d;
                    target = e;
                }
            }
            if (target != null) {
                Vec3 want = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(head).normalize();
                dir[0] = dir[0].scale(0.78).add(want.scale(0.22)).normalize();
                if (best < 2.2 * 2.2) {
                    done[0] = true;
                    detonate(level, player, head, seg, glow);
                    return;
                }
            }

            // извилистый полёт
            Vec3 side = new Vec3(-dir[0].z, 0.0, dir[0].x);
            Vec3 next = head.add(dir[0].scale(speed)).add(side.scale(Math.cos(i * 0.5) * 0.32));
            if (level.getBlockState(net.minecraft.core.BlockPos.containing(next)).blocksMotion()) {
                done[0] = true;
                detonate(level, player, head, seg, glow);
                return;
            }
            Vec3 g = Arcane.ground(level, next);
            next = new Vec3(next.x, Math.max(next.y, g.y + 1.0), next.z);
            trail.add(next);

            for (int k = 0; k < segments; k++) {
                int idx = Math.max(0, trail.size() - 1 - k * 2);
                seg[k].setAnchor(trail.get(idx));
            }
            for (Visual v : glow) {
                v.setAnchor(next);
            }
            level.sendParticles(ParticleTypes.FLAME, next.x, next.y, next.z, Fx.n(5), 0.35, 0.35, 0.35, 0.03);
            level.sendParticles(ParticleTypes.LAVA, next.x, next.y, next.z, Fx.n(1), 0.3, 0.3, 0.3, 0.0);
            if (i % 4 == 0) {
                Arcane.ring(level, g, 0.8F, 4.5F, COLOR, 6);
                Fx.sound(level, next, SoundEvents.FIRE_AMBIENT, 1.0F, 1.2F);
            }
            if (i == duration - 1) {
                done[0] = true;
                detonate(level, player, next, seg, glow);
            }
        });
        return true;
    }

    /** Взрыв огненного змея. */
    private static void detonate(ServerLevel level, Player player, Vec3 c, Visual[] seg, List<Visual> glow) {
        for (Visual v : seg) {
            v.shrinkAndRemove(4);
        }
        for (Visual v : glow) {
            v.shrinkAndRemove(4);
        }
        final Vec3 g = Arcane.ground(level, c);
        Fx.sound(level, c, SoundEvents.GENERIC_EXPLODE, 1.6F, 0.8F);
        Fx.sound(level, c, SoundEvents.DRAGON_FIREBALL_EXPLODE, 1.4F, 0.9F);
        Fx.screenFx(level, c, 26.0, 1.5F, 10, Fx.argb(90, 255, 150, 50), 8);
        Fx.shake(level, c, 18.0, 1.2F, 7);
        Fx.particles(level, ParticleTypes.FLAME, c, 80, 2.4, 0.3);
        Fx.particles(level, ParticleTypes.LAVA, c, 20, 1.5, 0.0);
        Arcane.impact(level, g, 12.0F, COLOR);
        Arcane.pillar(level, g, 14.0F, 4.2F, COLOR, 14);
        Arcane.vortex(level, g, 6.0F, 4.6F, COLOR, 18);
        Arcane.crystalBurst(level, g, 9, 1.0F, 5.0F, 1.8F, 3.8F, COLOR, 28);
        Arcane.ring(level, g, 2.0F, 14.0F, COLOR, 8);
        for (LivingEntity e : Fx.enemiesAround(level, player, c, 6.0)) {
            Fx.magic(player, e, 12.0F);
            e.setSecondsOnFire(6);
            Fx.launch(e, new Vec3(0.0, 0.9, 0.0));
        }
    }

    @Override
    protected int glyphModel() {
        return Arcane.GLYPH_FIRE;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareMain() {
        return ParticleTypes.FLAME;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareAccent() {
        return ParticleTypes.LAVA;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        target.setSecondsOnFire(5);
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.FLAME, c, 18, 0.35, 0.06);
        Fx.particles(level, ParticleTypes.SMALL_FLAME, c, 10, 0.4, 0.04);
        Fx.particles(level, ParticleTypes.LAVA, c, 4, 0.3, 0.0);
        Fx.sound(level, c, SoundEvents.FIRECHARGE_USE, 0.6F, 1.3F);
        Fx.sound(level, c, SoundEvents.LAVA_POP, 0.7F, 1.2F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.FLAME, h.x, h.y, h.z, Fx.n(2), 0.12, 0.2, 0.12, 0.01);
        if (level.random.nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.LAVA, h.x, h.y, h.z, Fx.n(1), 0.1, 0.1, 0.1, 0.0);
        }
    }

    /** В руке: огнестойкость. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true));
    }
}
