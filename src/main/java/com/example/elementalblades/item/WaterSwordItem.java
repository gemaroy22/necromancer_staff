package com.example.elementalblades.item;

import com.example.elementalblades.util.Arcane;
import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Меч Воды: ПКМ — Приливный рывок, Shift+ПКМ — Целебный прилив. */
public class WaterSwordItem extends ElementalSwordItem {
    public WaterSwordItem(Properties properties) {
        super(properties, 0x2A8CCF, 60, 260, 240);
    }

    private static final int COLOR = 0x2A8CCF;

    private static Vector3f flat(float size) {
        return new Vector3f(size, 1.0F, size);
    }

    /** Приливный рывок: бросок вперёд в водяном пузыре, за тобой остаются волновые кольца. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        Vec3 look = player.getLookAngle();
        Fx.launch(player, new Vec3(look.x * 1.7, look.y * 0.8 + 0.15, look.z * 1.7));
        player.fallDistance = 0.0F;
        player.clearFire();
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20, 1));

        Vec3 start = player.position();
        Fx.sound(level, start, SoundEvents.TRIDENT_RIPTIDE_1, 1.0F, 1.0F);
        Fx.sound(level, start, SoundEvents.GENERIC_SPLASH, 1.0F, 1.2F);
        Fx.sound(level, start, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.0F, 1.0F);
        Fx.screenFx(level, start, 14.0, 0.8F, 8, Fx.argb(50, 70, 170, 255), 8);

        Arcane.impact(level, start.add(0.0, 0.1, 0.0), 4.5F, COLOR);
        Arcane.slash(level, start.add(look.scale(1.0)).add(0.0, 1.0, 0.0), look, 9.0F, 5.0F, 90.0F, Arcane.light(COLOR));

        // 3D: водяной пузырь вокруг игрока на время рывка
        final Visual bubbleOuter = Visual.block(level, Blocks.CYAN_STAINED_GLASS, start.add(0.0, 1.0, 0.0),
                new Vector3f(1.5F, 2.2F, 1.5F), new Quaternionf());
        final Visual bubbleInner = Visual.block(level, Blocks.BLUE_STAINED_GLASS, start.add(0.0, 1.0, 0.0),
                new Vector3f(1.1F, 1.8F, 1.1F), Visual.spin(45.0F, 0.0F, 1.0F, 0.0F));

        final Set<LivingEntity> hit = new HashSet<>();
        TaskScheduler.repeat(12, 1, i -> {
            if (i == 11) {
                bubbleOuter.shrinkAndRemove(4);
                bubbleInner.shrinkAndRemove(4);
            }
            if (!player.isAlive()) {
                return;
            }
            Vec3 pos = player.position().add(0.0, 0.9, 0.0);
            bubbleOuter.setAnchor(player.position().add(0.0, 1.0, 0.0));
            bubbleInner.setAnchor(player.position().add(0.0, 1.0, 0.0));

            // 3D: кольцо-волна перпендикулярно направлению рывка, расширяется и пропадает
            if (i < 10) {
                Visual ring = Visual.sprite(level, i % 2 == 0 ? Arcane.RING : Arcane.SEAL, i % 2 == 0 ? COLOR : Arcane.light(COLOR),
                        pos, flat(1.4F), Arcane.orient(player.getLookAngle(), 0.0F));
                ring.animate(Vec3.ZERO, flat(5.4F), Arcane.orient(player.getLookAngle(), 70.0F), 6);
                TaskScheduler.schedule(8, () -> ring.shrinkAndRemove(3));
            }
            if (i == 11) {
                Arcane.impact(level, player.position().add(0.0, 0.1, 0.0), 4.5F, COLOR);
            }

            level.sendParticles(ParticleTypes.SPLASH, pos.x, pos.y, pos.z, Fx.n(25), 0.5, 0.6, 0.5, 0.2);
            level.sendParticles(ParticleTypes.BUBBLE, pos.x, pos.y, pos.z, Fx.n(10), 0.5, 0.6, 0.5, 0.1);
            level.sendParticles(ParticleTypes.BUBBLE_POP, pos.x, pos.y, pos.z, Fx.n(6), 0.5, 0.6, 0.5, 0.05);
            player.fallDistance = 0.0F;

            for (LivingEntity e : Fx.enemiesAround(level, player, pos, 2.2)) {
                if (hit.add(e)) {
                    Fx.hit(player, e, 8.0F);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                    Fx.launch(e, player.getLookAngle().scale(0.9).add(0.0, 0.4, 0.0));
                    Vec3 c = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
                    Fx.particles(level, ParticleTypes.SPLASH, c, 30, 0.4, 0.2);
                    Fx.sound(level, c, SoundEvents.GENERIC_SPLASH, 0.8F, 1.0F);
                    Fx.sound(level, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.8F, 1.1F);
                }
            }
        });
        return true;
    }

    /** Целебный прилив: над головой собирается водяная сфера, затем она лопается волнами и дождём. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final double radius = 7.0;
        Vec3 start = player.position();

        Fx.sound(level, start, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.6F);
        Fx.sound(level, start, SoundEvents.AMBIENT_UNDERWATER_ENTER, 1.0F, 1.0F);
        Fx.sound(level, start, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1.5F, 1.0F);

        // 3D: круг исцеления на земле и светящийся шар над головой
        Arcane.groundSeal(level, start, 7.0F, COLOR, Arcane.GLYPH_WATER, Arcane.WEB, 40);
        Arcane.skySeal(level, start, 5.5F, 4.0F, COLOR, 22);
        final List<Visual> orb = Arcane.orb(level, start.add(0.0, 3.0, 0.0), 3.2F, COLOR, 11);

        TaskScheduler.repeat(10, 1, i -> {
            if (!player.isAlive()) {
                return;
            }
            Vec3 pos = player.position().add(0.0, 3.0, 0.0);
            for (Visual v : orb) {
                v.setAnchor(pos);
            }
            Fx.particles(level, ParticleTypes.BUBBLE_POP, pos, 3, 0.8, 0.02);
        });

        // через 10 тиков сфера лопается
        TaskScheduler.schedule(10, () -> {
            if (!player.isAlive()) {
                return;
            }
            Vec3 c = player.position();
            heal(level, player, c, radius);
            burstEffects(level, c, radius);
        });
        return true;
    }

    private void heal(ServerLevel level, Player player, Vec3 c, double radius) {
        // лечим себя и других игроков в радиусе
        AABB box = new AABB(c.x - radius, c.y - radius, c.z - radius, c.x + radius, c.y + radius, c.z + radius);
        List<Player> allies = level.getEntitiesOfClass(Player.class, box,
                p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(c) <= radius * radius);
        for (Player ally : allies) {
            ally.heal(6.0F);
            ally.clearFire();
            ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
            ally.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 400, 0));
            Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, ally.position().add(0.0, 1.0, 0.0), 14, 0.4, 0.0);
        }

        // враги (не игроки) — урон и замедление
        for (LivingEntity e : Fx.enemiesAround(level, player, c, radius)) {
            if (e instanceof Player) {
                continue;
            }
            Fx.magic(player, e, 5.0F);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
            Vec3 away = e.position().subtract(c);
            away = new Vec3(away.x, 0.0, away.z).normalize();
            Fx.launch(e, away.scale(0.6).add(0.0, 0.3, 0.0));
        }
    }

    private static int w2color(int delay) {
        return delay == 0 ? COLOR : Arcane.light(COLOR);
    }

    private void burstEffects(ServerLevel level, Vec3 c, double radius) {
        Fx.sound(level, c, SoundEvents.GENERIC_SPLASH, 1.5F, 0.8F);
        Fx.sound(level, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2F, 0.7F);
        Fx.sound(level, c, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 1.2F);
        Fx.screenFx(level, c, 20.0, 1.0F, 10, Fx.argb(70, 90, 190, 255), 12);

        // 3D: вспышка, столб света, вихрь и три волны-кольца
        Arcane.impact(level, c, 9.0F, COLOR);
        Arcane.pillar(level, c, 14.0F, 5.0F, COLOR, 22);
        Arcane.vortex(level, c, 6.0F, 5.5F, COLOR, 26);
        for (int w = 0; w < 3; w++) {
            final int delay = w * 3;
            TaskScheduler.schedule(delay, () ->
                    Arcane.ring(level, c, 1.5F, (float) (radius * 2.2), w2color(delay), 9));
        }

        // 3D: стеклянные "капли" падают сверху
        RandomSource random = level.random;
        for (int k = 0; k < 12; k++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double d = Math.sqrt(random.nextDouble()) * radius;
            Vec3 top = c.add(Math.cos(a) * d, 7.0, Math.sin(a) * d);
            Vec3 bottom = c.add(Math.cos(a) * d, 0.8, Math.sin(a) * d);
            Visual drop = Visual.block(level, Blocks.CYAN_STAINED_GLASS, top,
                    new Vector3f(0.08F, 1.6F, 0.08F), new Quaternionf());
            drop.animateTo(bottom, new Vector3f(0.08F, 1.6F, 0.08F), new Quaternionf(), 6);
            drop.removeAfter(11);
        }

        TaskScheduler.repeat(24, 1, i -> {
            if (i < 8) {
                Fx.ring(level, ParticleTypes.SPLASH, c.add(0.0, 0.2, 0.0), 1.0 + i * 0.85, 30 + i * 6, 0.0);
                Fx.ring(level, ParticleTypes.BUBBLE_POP, c.add(0.0, 0.5, 0.0), 1.0 + i * 0.85, 20 + i * 4, 0.0);
            }
            RandomSource rnd = level.random;
            for (int k = 0; k < 18; k++) {
                double a = rnd.nextDouble() * Math.PI * 2.0;
                double d = Math.sqrt(rnd.nextDouble()) * radius;
                level.sendParticles(ParticleTypes.RAIN,
                        c.x + Math.cos(a) * d, c.y + 3.0, c.z + Math.sin(a) * d, Fx.n(1), 0.0, 0.2, 0.0, 0.0);
            }
            level.sendParticles(ParticleTypes.BUBBLE, c.x, c.y + 0.3, c.z, Fx.n(6), 0.3, 0.8, 0.3, 0.05);
        });
    }

    /** Водяной пузырь: в точке прицела раздувается пузырь, 1 секунду затягивает врагов к центру и взрывается. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final Vec3 ground = Fx.rayTarget(player, 18.0);
        final Vec3 c = ground.add(0.0, 1.5, 0.0);
        final double pullRadius = 9.0;
        final double blastRadius = 6.5;

        Fx.sound(level, c, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 1.6F, 0.7F);
        Fx.sound(level, c, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.4F, 0.6F);
        Fx.sound(level, c, SoundEvents.GENERIC_SPLASH, 1.2F, 0.6F);
        Fx.screenFx(level, c, 24.0, 0.6F, 6, Fx.argb(50, 20, 80, 170), 6);

        // 3D: печать на земле, шар свечения и стеклянное ядро-пузырь
        Arcane.groundSeal(level, ground, 6.0F, COLOR, Arcane.GLYPH_WATER, Arcane.WEB, 26);
        final List<Visual> glow = Arcane.orb(level, c, 6.0F, COLOR, 24);
        Arcane.shockSphere(level, c, 1.0F, 5.0F, COLOR, 8);
        final Quaternionf tilt = new Quaternionf().rotateY((float) Math.toRadians(45.0)).rotateX((float) Math.toRadians(35.0));
        final Visual shell = Visual.block(level, Blocks.CYAN_STAINED_GLASS, c, new Vector3f(0.6F, 0.6F, 0.6F), tilt);
        final Visual core = Visual.block(level, Blocks.BLUE_STAINED_GLASS, c, new Vector3f(0.3F, 0.3F, 0.3F), tilt);
        shell.animate(Vec3.ZERO, new Vector3f(3.4F, 3.4F, 3.4F), tilt, 6);
        core.animate(Vec3.ZERO, new Vector3f(2.2F, 2.2F, 2.2F),
                new Quaternionf().rotateY((float) Math.toRadians(135.0)).rotateX((float) Math.toRadians(80.0)), 6);

        // 20 тиков притяжения
        TaskScheduler.repeat(20, 1, i -> {
            for (LivingEntity e : Fx.enemiesAround(level, player, c, pullRadius)) {
                Vec3 to = c.subtract(e.position().add(0.0, e.getBbHeight() * 0.5, 0.0));
                double dist = to.length();
                if (dist < 0.9) {
                    Fx.launch(e, Vec3.ZERO);
                    continue;
                }
                Vec3 pull = to.normalize().scale(Math.min(0.55, 0.2 + dist * 0.08));
                Fx.launch(e, new Vec3(pull.x, Math.max(-0.1, Math.min(0.25, pull.y)), pull.z));
                e.fallDistance = 0.0F;
            }
            if (i % 5 == 0) {
                Arcane.ring(level, c.subtract(0.0, 1.0, 0.0), 8.5F, 1.0F, i % 10 == 0 ? Arcane.light(COLOR) : COLOR, 6);
                Fx.sound(level, c, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 1.0F, 0.8F + i * 0.02F);
            }
            // пузырь пульсирует и слегка сжимается перед взрывом
            if (i % 4 == 0) {
                float s = 3.4F + (i % 8 == 0 ? 0.5F : -0.2F) - i * 0.03F;
                shell.resize(s, s, s, 4);
            }
            // частицы втягиваются внутрь
            RandomSource rnd = level.random;
            for (int k = 0; k < 10; k++) {
                double a = rnd.nextDouble() * Math.PI * 2.0;
                double d = 5.0 + rnd.nextDouble() * 4.0;
                double y = (rnd.nextDouble() - 0.4) * 3.0;
                Vec3 from = c.add(Math.cos(a) * d, y, Math.sin(a) * d);
                Vec3 dir = c.subtract(from).normalize().scale(0.6);
                level.sendParticles(ParticleTypes.BUBBLE, from.x, from.y, from.z, 0, dir.x, dir.y, dir.z, 1.0);
            }
            level.sendParticles(ParticleTypes.SPLASH, c.x, c.y, c.z, Fx.n(4), 0.5, 0.5, 0.5, 0.1);
        });

        // через секунду — взрыв
        TaskScheduler.schedule(20, () -> {
            shell.shrinkAndRemove(3);
            core.shrinkAndRemove(3);
            Fx.sound(level, c, SoundEvents.GENERIC_EXPLODE, 1.6F, 1.1F);
            Fx.sound(level, c, SoundEvents.GENERIC_SPLASH, 1.8F, 0.6F);
            Fx.sound(level, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.4F, 0.6F);
            Fx.sound(level, c, SoundEvents.AMETHYST_BLOCK_BREAK, 1.5F, 0.8F);
            Fx.screenFx(level, c, 28.0, 1.2F, 10, Fx.argb(80, 60, 150, 255), 12);
            Fx.shake(level, c, 24.0, 1.2F, 8);

            Arcane.impact(level, c, 12.0F, COLOR);
            Arcane.shockSphere(level, c, 1.5F, 15.0F, Arcane.light(COLOR), 10);
            Arcane.ring(level, ground.add(0.0, 0.1, 0.0), 1.0F, 16.0F, COLOR, 9);
            Arcane.vortex(level, ground, 7.0F, 5.0F, COLOR, 22);
            Arcane.crystalBurst(level, c, 10, 1.0F, 3.5F, -0.5F, 2.5F, Arcane.light(COLOR), 28);

            level.sendParticles(ParticleTypes.SPLASH, c.x, c.y, c.z, Fx.n(120), 2.5, 1.5, 2.5, 0.35);
            level.sendParticles(ParticleTypes.BUBBLE_POP, c.x, c.y, c.z, Fx.n(80), 2.5, 1.5, 2.5, 0.25);
            level.sendParticles(ParticleTypes.FALLING_WATER, c.x, c.y + 1.0, c.z, Fx.n(80), 3.0, 1.5, 3.0, 0.0);
            Fx.expandingRing(level, ParticleTypes.SPLASH, c, 0.8, blastRadius + 2.0, 60, 8);

            for (LivingEntity e : Fx.enemiesAround(level, player, c, blastRadius)) {
                Fx.magic(player, e, 14.0F);
                Vec3 away = e.position().subtract(c);
                away = new Vec3(away.x, 0.0, away.z);
                away = away.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 0.0) : away.normalize();
                Fx.launch(e, away.scale(1.1).add(0.0, 0.7, 0.0));
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
            }
            for (Visual v : glow) {
                v.shrinkAndRemove(3);
            }
        });
        return true;
    }

    @Override
    protected int glyphModel() {
        return Arcane.GLYPH_WATER;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareMain() {
        return ParticleTypes.SPLASH;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareAccent() {
        return ParticleTypes.BUBBLE_POP;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.SPLASH, c, 25, 0.4, 0.15);
        Fx.particles(level, ParticleTypes.BUBBLE_POP, c, 10, 0.4, 0.05);
        Fx.sound(level, c, SoundEvents.GENERIC_SPLASH, 0.6F, 1.4F);
        Fx.sound(level, c, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 0.8F, 1.3F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.DRIPPING_WATER, h.x, h.y, h.z, Fx.n(1), 0.12, 0.1, 0.12, 0.0);
        level.sendParticles(ParticleTypes.BUBBLE_POP, h.x, h.y, h.z, Fx.n(1), 0.15, 0.2, 0.15, 0.0);
        if (level.random.nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.SPLASH, h.x, h.y, h.z, Fx.n(2), 0.15, 0.1, 0.15, 0.0);
        }
    }

    /** В руке: подводное дыхание, а в воде ещё и грация дельфина. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, true));
        if (player.isInWaterOrBubble()) {
            player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, true));
        }
    }
}
