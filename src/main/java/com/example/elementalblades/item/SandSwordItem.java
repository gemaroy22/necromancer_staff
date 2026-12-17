package com.example.elementalblades.item;

import com.example.elementalblades.util.Arcane;
import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Меч Песка: Песчаный смерч, Бархан, Песчаный саркофаг. */
public class SandSwordItem extends ElementalSwordItem {
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    public SandSwordItem(Properties properties) {
        super(properties, 0xE3C078, 90, 220, 380);
    }

    private static final int COLOR = 0xE3C078;

    private static BlockParticleOption sandDust() {
        return new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
    }

    private static void blind(LivingEntity e, int ticks) {
        e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0));
    }

    // ------------------------------------------------------------------ 1. Песчаный смерч

    /** Песчаный смерч: торнадо катится вперёд 18 блоков, затягивает врагов, слепит и бьёт. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        final Vec3 look = player.getLookAngle();
        Vec3 flatRaw = new Vec3(look.x, 0.0, look.z).normalize();
        final Vec3 dir = flatRaw.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flatRaw;
        final Vec3 start = Arcane.ground(level, player.position().add(dir.scale(2.0)));
        final int duration = 36;
        final double speed = 0.5;

        Fx.sound(level, start, SoundEvents.SAND_BREAK, 1.5F, 0.5F);
        Fx.sound(level, start, SoundEvents.ENDER_DRAGON_FLAP, 1.4F, 0.7F);
        Fx.screenFx(level, start, 16.0, 0.7F, 8, Fx.argb(50, 230, 200, 120), 6);

        // 3D: вихрь и печать с иероглифом едут вместе со смерчем
        final List<Visual> follow = new ArrayList<>(Arcane.vortex(level, start, 7.5F, 3.4F, COLOR, duration + 4));
        final List<Visual> seal = Arcane.groundSeal(level, start, 4.4F, COLOR, Arcane.GLYPH_SAND, Arcane.STAR, duration + 4);
        Arcane.impact(level, start, 5.0F, COLOR);

        TaskScheduler.repeat(duration, 1, i -> {
            final Vec3 c = Arcane.ground(level, start.add(dir.scale(speed * (i + 1))));
            for (Visual v : follow) {
                v.setAnchor(c);
            }
            for (Visual v : seal) {
                v.setAnchor(c.add(0.0, 0.05, 0.0));
            }
            level.sendParticles(sandDust(), c.x, c.y + 1.8, c.z, Fx.n(10), 1.0, 1.6, 1.0, 0.05);
            if (i % 4 == 0) {
                level.sendParticles(ParticleTypes.POOF, c.x, c.y + 0.4, c.z, Fx.n(2), 1.0, 0.2, 1.0, 0.04);
            }
            if (i % 3 == 0) {
                for (LivingEntity e : Fx.enemiesAround(level, player, c.add(0.0, 1.0, 0.0), 3.4)) {
                    Vec3 to = c.subtract(e.position());
                    Fx.launch(e, new Vec3(to.x * 0.2, 0.32, to.z * 0.2));
                    blind(e, 30);
                    if (i % 6 == 0) {
                        Fx.magic(player, e, 2.5F);
                    }
                }
            }
            if (i % 6 == 0) {
                Arcane.ring(level, c, 1.0F, 7.0F, COLOR, 6);
                Fx.sound(level, c, SoundEvents.SAND_HIT, 0.9F, 0.6F);
            }
            if (i == duration - 1) {
                Arcane.impact(level, c, 6.0F, COLOR);
                Arcane.pillar(level, c, 7.0F, 2.4F, COLOR, 10);
                for (LivingEntity e : Fx.enemiesAround(level, player, c.add(0.0, 1.0, 0.0), 4.0)) {
                    Fx.magic(player, e, 4.0F);
                    Fx.launch(e, new Vec3(dir.x * 0.5, 0.8, dir.z * 0.5));
                }
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ 2. Бархан

    /** Бархан: перед тобой вырастает стена из песка, отбрасывает врагов; ты получаешь поглощение и защиту. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final Vec3 look = player.getLookAngle();
        Vec3 flatRaw = new Vec3(look.x, 0.0, look.z).normalize();
        final Vec3 flat = flatRaw.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flatRaw;
        final Vec3 side = new Vec3(-flat.z, 0.0, flat.x);
        final Vec3 center = Arcane.ground(level, player.position().add(flat.scale(3.4)));

        Fx.sound(level, center, SoundEvents.SAND_BREAK, 1.6F, 0.5F);
        Fx.sound(level, center, SoundEvents.GRAVEL_BREAK, 1.4F, 0.6F);
        Fx.sound(level, center, SoundEvents.GENERIC_EXPLODE, 0.6F, 1.4F);
        Fx.screenFx(level, center, 14.0, 0.9F, 8, Fx.argb(50, 230, 200, 120), 6);

        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 1));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 0));

        // 3D: печать под стеной и колонны света по краям
        Arcane.groundSeal(level, center, 5.6F, COLOR, Arcane.GLYPH_SAND, Arcane.RUNES, 28);
        Arcane.impact(level, center, 7.0F, COLOR);
        Arcane.ring(level, center, 1.0F, 12.0F, COLOR, 8);

        // стена из девяти колонн: середина выше краёв
        final List<Visual> columns = new ArrayList<>();
        for (int k = -4; k <= 4; k++) {
            final int kk = k;
            final Vec3 pos = Arcane.ground(level, center.add(side.scale(k)));
            final float h = 3.0F - Math.abs(k) * 0.32F + level.random.nextFloat() * 0.4F;
            TaskScheduler.schedule(Math.abs(k), () -> {
                Visual v = Visual.block(level, kk % 2 == 0 ? Blocks.SAND : Blocks.SANDSTONE, pos.add(0.0, 0.05, 0.0),
                        new Vector3f(1.05F, 0.1F, 1.05F), new Quaternionf());
                v.animateTo(pos.add(0.0, h / 2.0, 0.0), new Vector3f(1.05F, h, 1.05F), new Quaternionf(), 5);
                columns.add(v);
                Fx.particles(level, sandDust(), pos.add(0.0, 0.5, 0.0), 14, 0.5, 0.12);
            });
        }
        Arcane.pillar(level, center.add(side.scale(4.0)), 8.0F, 1.8F, COLOR, 14);
        Arcane.pillar(level, center.add(side.scale(-4.0)), 8.0F, 1.8F, COLOR, 14);

        // удар: враги перед стеной отброшены
        for (LivingEntity e : Fx.enemiesAround(level, player, center.add(0.0, 1.0, 0.0), 5.5)) {
            Fx.magic(player, e, 5.0F);
            blind(e, 40);
            Fx.launch(e, new Vec3(flat.x * 1.3, 0.55, flat.z * 1.3));
        }

        TaskScheduler.schedule(26, () -> {
            for (Visual v : columns) {
                v.shrinkAndRemove(6);
            }
            Fx.particles(level, sandDust(), center.add(0.0, 1.0, 0.0), 40, 3.0, 0.1);
            Fx.sound(level, center, SoundEvents.SAND_BREAK, 1.0F, 0.8F);
        });
        return true;
    }

    // ------------------------------------------------------------------ 3. Песчаный саркофаг

    /** Песчаный саркофаг: враг в прицеле замурован в песчанике на 2,5 секунды, затем саркофаг взрывается. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final Vec3 aim = Fx.rayTarget(player, 22.0);
        LivingEntity chosen = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity e : Fx.enemiesAround(level, player, aim, 7.0)) {
            double d = e.position().distanceToSqr(aim);
            if (d < best) {
                best = d;
                chosen = e;
            }
        }
        if (chosen == null) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("hud.elementalblades.notarget"), true);
            return false;
        }
        final LivingEntity victim = chosen;
        final Vec3 base = Arcane.ground(level, victim.position());
        final double radius = 4.5;
        final int duration = 52;
        final float h = Math.max(2.4F, victim.getBbHeight() + 0.7F);

        Fx.sound(level, base, SoundEvents.SAND_BREAK, 1.6F, 0.5F);
        Fx.sound(level, base, SoundEvents.STONE_PLACE, 1.6F, 0.6F);
        Fx.sound(level, base, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, 0.8F, 0.6F);
        Fx.screenFx(level, base, 20.0, 0.8F, 8, Fx.argb(50, 230, 200, 120), 6);

        // 3D: печать и небо над саркофагом
        Arcane.groundSeal(level, base, 5.2F, COLOR, Arcane.GLYPH_SAND, Arcane.WEB, duration + 4);
        Arcane.skySeal(level, base, 7.0F, 4.0F, COLOR, duration + 4);
        Arcane.ring(level, base, 1.0F, 10.0F, COLOR, 8);

        // 3D: четыре стенки и крышка из песчаника
        final List<Visual> tomb = new ArrayList<>();
        final double[][] sides = {{1.15, 0.0}, {-1.15, 0.0}, {0.0, 1.15}, {0.0, -1.15}};
        for (double[] sd : sides) {
            final float w = sd[0] != 0.0 ? 0.5F : 2.8F;
            final float d = sd[1] != 0.0 ? 0.5F : 2.8F;
            final Vec3 pos = base.add(sd[0], 0.0, sd[1]);
            Visual v = Visual.block(level, Blocks.SANDSTONE, pos.add(0.0, 0.05, 0.0), new Vector3f(w, 0.1F, d), new Quaternionf());
            v.animateTo(pos.add(0.0, h / 2.0, 0.0), new Vector3f(w, h, d), new Quaternionf(), 6);
            tomb.add(v);
        }
        Visual lid = Visual.block(level, Blocks.CHISELED_SANDSTONE, base.add(0.0, h + 5.0, 0.0), new Vector3f(3.0F, 0.5F, 3.0F), new Quaternionf());
        lid.animateTo(base.add(0.0, h + 0.25, 0.0), new Vector3f(3.0F, 0.5F, 3.0F), new Quaternionf(), 7);
        tomb.add(lid);

        TaskScheduler.repeat(duration, 1, i -> {
            if (victim.isAlive() && i % 2 == 0) {
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 8, 6));
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 8, 3));
                victim.addEffect(new MobEffectInstance(MobEffects.JUMP, 8, 128));
                Vec3 m = victim.getDeltaMovement();
                Fx.launch(victim, new Vec3(0.0, Math.min(m.y, 0.0), 0.0));
            }
            if (i % 10 == 4 && victim.isAlive()) {
                Fx.magic(player, victim, 3.0F);
                Fx.particles(level, sandDust(), base.add(0.0, 1.0, 0.0), 18, 0.6, 0.08);
                Fx.sound(level, base, SoundEvents.SAND_HIT, 1.0F, 0.6F);
            }
            if (i == duration - 1) {
                for (Visual v : tomb) {
                    v.shrinkAndRemove(4);
                }
                Fx.sound(level, base, SoundEvents.GENERIC_EXPLODE, 1.5F, 0.8F);
                Fx.sound(level, base, SoundEvents.STONE_BREAK, 1.8F, 0.6F);
                Fx.screenFx(level, base, 24.0, 1.4F, 10, Fx.argb(70, 230, 200, 120), 8);
                Fx.shake(level, base, 16.0, 0.9F, 6);
                Fx.particles(level, sandDust(), base.add(0.0, 1.2, 0.0), 80, 2.2, 0.25);
                Arcane.impact(level, base, 12.0F, COLOR);
                Arcane.pillar(level, base, 14.0F, 4.0F, COLOR, 14);
                Arcane.vortex(level, base, 6.0F, 4.6F, COLOR, 18);
                Arcane.crystalBurst(level, base, 9, 1.0F, (float) (radius * 0.9), 1.8F, 3.8F, COLOR, 28);
                Arcane.ring(level, base, 2.0F, (float) (radius * 2.6), COLOR, 8);
                for (LivingEntity e : Fx.enemiesAround(level, player, base.add(0.0, 1.0, 0.0), radius)) {
                    Fx.magic(player, e, e == victim ? 14.0F : 8.0F);
                    blind(e, 60);
                    Fx.launch(e, new Vec3(0.0, 0.9, 0.0));
                }
            }
        });
        return true;
    }

    @Override
    protected int glyphModel() {
        return Arcane.GLYPH_SAND;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareMain() {
        return sandDust();
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareAccent() {
        return ParticleTypes.POOF;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        blind(target, 40);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0));
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, sandDust(), c, 25, 0.4, 0.1);
        Fx.particles(level, ParticleTypes.POOF, c, 5, 0.3, 0.02);
        Fx.sound(level, c, SoundEvents.SAND_BREAK, 0.8F, 1.0F);
        Fx.sound(level, c, SoundEvents.SAND_HIT, 0.8F, 1.2F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(sandDust(), h.x, h.y, h.z, Fx.n(3), 0.15, 0.2, 0.15, 0.02);
        if (level.random.nextInt(4) == 0) {
            level.sendParticles(ParticleTypes.POOF, h.x, h.y, h.z, Fx.n(1), 0.1, 0.1, 0.1, 0.01);
        }
    }

    /** В руке: Спешка (ускоренная добыча). */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 60, 0, true, false, true));
    }
}
