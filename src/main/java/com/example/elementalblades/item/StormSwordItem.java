package com.example.elementalblades.item;

import com.example.elementalblades.util.Arcane;
import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Меч Шторма: ПКМ — Удар молнии (с цепной дугой), Shift+ПКМ — Грозовой вихрь. */
public class StormSwordItem extends ElementalSwordItem {
    public StormSwordItem(Properties properties) {
        super(properties, 0xFFE53A, 80, 300, 120);
    }

    private static final int COLOR = 0xFFE53A;

    /** Молния в точку прицела, дуга от меча и цепная дуга на ближайших врагов. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        final Vec3 target = Fx.rayTarget(player, 32.0);

        spawnBolt(level, target);
        Fx.sound(level, target, SoundEvents.LIGHTNING_BOLT_THUNDER, 2.0F, 1.0F);
        Fx.sound(level, player.position(), SoundEvents.TRIDENT_THUNDER, 1.0F, 1.4F);
        Fx.screenFx(level, target, 28.0, 1.8F, 8, Fx.argb(110, 255, 255, 235), 5);

        // 3D: светящаяся дуга от меча к точке удара и ударная волна по земле
        Visual.lightning(level, Fx.handPos(player), target.add(0.0, 1.0, 0.0));
        // 3D: громовая печать на земле, звёздное небо над целью, столб света и вспышка
        Arcane.groundSeal(level, target, 4.6F, COLOR, Arcane.GLYPH_STORM, Arcane.STAR, 30);
        Arcane.skySeal(level, target, 12.0F, 5.5F, COLOR, 24);
        Arcane.pillar(level, target, 22.0F, 3.4F, COLOR, 10);
        Arcane.impact(level, target, 9.0F, COLOR);

        Fx.ring(level, ParticleTypes.ELECTRIC_SPARK, target.add(0.0, 0.2, 0.0), 2.5, 24, 0.1);
        Fx.particles(level, ParticleTypes.CLOUD, target.add(0.0, 0.5, 0.0), 12, 0.5, 0.05);
        Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, target.add(0.0, 1.0, 0.0), 40, 0.6, 0.4);

        Set<LivingEntity> struck = new HashSet<>(Fx.enemiesAround(level, player, target, 3.5));
        for (LivingEntity e : struck) {
            Fx.magic(player, e, 11.0F);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0));
            Fx.launch(e, new Vec3(0.0, 0.55, 0.0));
        }

        List<LivingEntity> chain = new ArrayList<>(Fx.enemiesAround(level, player, target, 9.0));
        chain.removeAll(struck);
        chain.sort(Comparator.comparingDouble(e -> e.distanceToSqr(target)));

        Vec3 previous = target.add(0.0, 1.0, 0.0);
        int links = Math.min(3, chain.size());
        for (int i = 0; i < links; i++) {
            LivingEntity e = chain.get(i);
            final Vec3 from = previous;
            previous = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
            TaskScheduler.schedule(4 + i * 3, () -> {
                if (!e.isAlive()) {
                    return;
                }
                Vec3 to = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
                Visual.lightning(level, from, to);
                Arcane.impact(level, e.position(), 3.5F, Arcane.light(COLOR));
                Fx.line(level, ParticleTypes.ELECTRIC_SPARK, from, to, 0.25);
                Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, to, 25, 0.4, 0.3);
                Fx.sound(level, to, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8F, 1.6F);
                Fx.shake(level, to, 12.0, 0.8F, 4);
                Fx.magic(player, e, 6.0F);
            });
        }
        return true;
    }

    /** Шаровая молния: медленный сгусток плывёт вперёд, бьёт дугами по врагам вокруг и взрывается в конце пути. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final int duration = 50;
        final double speed = 0.4;
        final Vec3 look = player.getLookAngle();
        final Vec3 dir = new Vec3(look.x, look.y * 0.35, look.z).normalize();
        final Vec3 start = player.getEyePosition().add(dir.scale(1.5));

        Fx.sound(level, start, SoundEvents.TRIDENT_THUNDER, 1.2F, 1.4F);
        Fx.sound(level, start, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.7F, 1.6F);
        Fx.screenFx(level, start, 14.0, 0.7F, 8, Fx.argb(60, 255, 240, 120), 6);

        // 3D: светящийся шар и печать на земле под ним летят вместе
        final List<Visual> ball = new ArrayList<>(Arcane.orb(level, start, 2.8F, COLOR, duration + 4));
        final List<Visual> seal = Arcane.groundSeal(level, Arcane.ground(level, start), 3.8F, COLOR,
                Arcane.GLYPH_STORM, Arcane.WEB, duration + 4);
        final Vec3[] pos = {start};
        final boolean[] done = {false};

        TaskScheduler.repeat(duration, 1, i -> {
            if (done[0]) {
                return;
            }
            Vec3 next = pos[0].add(dir.scale(speed));
            if (level.getBlockState(net.minecraft.core.BlockPos.containing(next)).blocksMotion()) {
                done[0] = true;
                explodeBall(level, player, pos[0], ball);
                return;
            }
            final Vec3 g = Arcane.ground(level, next);
            final Vec3 c = new Vec3(next.x, Math.max(next.y, g.y + 1.3), next.z);
            pos[0] = c;
            for (Visual v : ball) {
                v.setAnchor(c);
            }
            for (Visual v : seal) {
                v.setAnchor(g.add(0.0, 0.05, 0.0));
            }
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, Fx.n(6), 0.6, 0.6, 0.6, 0.12);
            if (i % 3 == 0) {
                level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, Fx.n(2), 0.4, 0.4, 0.4, 0.02);
            }
            if (i % 5 == 0) {
                Fx.sound(level, c, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.5F, 1.9F);
                int zaps = 0;
                for (LivingEntity e : Fx.enemiesAround(level, player, c, 6.5)) {
                    if (zaps++ >= 3) {
                        break;
                    }
                    Visual.lightning(level, c, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0));
                    Fx.magic(player, e, 3.0F);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 1));
                }
            }
            if (i % 10 == 0) {
                Arcane.ring(level, g, 1.0F, 7.0F, COLOR, 6);
            }
            if (i == duration - 1) {
                done[0] = true;
                explodeBall(level, player, c, ball);
            }
        });
        return true;
    }

    /** Взрыв шаровой молнии. */
    private static void explodeBall(ServerLevel level, Player player, Vec3 c, List<Visual> ball) {
        for (Visual v : ball) {
            v.shrinkAndRemove(4);
        }
        final Vec3 g = Arcane.ground(level, c);
        Fx.sound(level, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.6F, 1.0F);
        Fx.sound(level, c, SoundEvents.GENERIC_EXPLODE, 1.2F, 1.3F);
        Fx.screenFx(level, c, 24.0, 1.4F, 10, Fx.argb(80, 255, 255, 220), 8);
        Fx.shake(level, c, 18.0, 1.2F, 7);
        Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, c, 70, 2.5, 0.35);
        spawnBolt(level, g);
        Arcane.impact(level, g, 12.0F, COLOR);
        Arcane.pillar(level, g, 14.0F, 4.0F, COLOR, 14);
        Arcane.crystalBurst(level, g, 8, 1.0F, 5.0F, 1.6F, 3.4F, COLOR, 26);
        Arcane.ring(level, g, 2.0F, 14.0F, COLOR, 8);
        for (LivingEntity e : Fx.enemiesAround(level, player, c, 5.5)) {
            Fx.magic(player, e, 10.0F);
            Fx.launch(e, new Vec3(0.0, 0.9, 0.0));
        }
    }

    /** Шаг молнии: мгновенный рывок на ~10 блоков вперёд, дуги молний по пути бьют врагов. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        Vec3 dest = Fx.dashDestination(level, player, 10.0);
        if (dest == null) {
            return false;
        }
        Vec3 start = player.position();
        Vec3 delta = dest.subtract(start);

        // 3D: три дуги вдоль пути, молнии в начале и в конце, волны по земле
        int pieces = 3;
        for (int i = 0; i < pieces; i++) {
            Vec3 a = start.add(delta.scale((double) i / pieces)).add(0.0, 1.0, 0.0);
            Vec3 b = start.add(delta.scale((double) (i + 1) / pieces)).add(0.0, 1.0, 0.0);
            Visual.lightning(level, a, b);
        }
        spawnBolt(level, start);
        spawnBolt(level, dest);
        // 3D: врата-печати в начале и конце шага, росчерки вдоль пути, столбы света и вспышки
        final Vec3 dir = delta.lengthSqr() < 1.0E-4 ? player.getLookAngle() : delta.normalize();
        Arcane.gate(level, start.add(0.0, 1.1, 0.0).add(dir.scale(1.0)), dir, 3.4F, COLOR, Arcane.GLYPH_STORM, 16);
        Arcane.gate(level, dest.add(0.0, 1.1, 0.0).add(dir.scale(-1.0)), dir, 3.4F, COLOR, Arcane.GLYPH_STORM, 16);
        Arcane.slash(level, start.add(0.0, 0.9, 0.0), dir, (float) delta.length(), 6.0F, 90.0F, Arcane.light(COLOR));
        Arcane.slash(level, start.add(0.0, 0.5, 0.0), dir, (float) delta.length(), 5.0F, 0.0F, COLOR);
        Arcane.pillar(level, start, 12.0F, 2.6F, COLOR, 10);
        Arcane.pillar(level, dest, 16.0F, 3.2F, COLOR, 12);
        Arcane.impact(level, start, 5.0F, COLOR);
        Arcane.impact(level, dest, 7.0F, COLOR);

        // урон тем, кто стоял на пути
        AABB path = player.getBoundingBox().expandTowards(delta).inflate(1.5);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, path, t -> Fx.isValidTarget(player, t))) {
            Fx.magic(player, e, 8.0F);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3));
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0));
            Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 25, 0.4, 0.3);
        }

        Fx.sound(level, start, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.2F, 1.4F);
        Fx.sound(level, dest, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0F, 1.2F);
        Fx.sound(level, dest, SoundEvents.TRIDENT_THUNDER, 1.0F, 1.6F);
        Fx.screenFx(level, dest, 24.0, 1.6F, 8, Fx.argb(90, 255, 255, 230), 5);

        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 2));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20, 1));
        serverPlayer.connection.teleport(dest.x, dest.y, dest.z, player.getYRot(), player.getXRot());
        player.fallDistance = 0.0F;
        return true;
    }

    private static void spawnBolt(ServerLevel level, Vec3 pos) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) {
            return;
        }
        bolt.moveTo(pos.x, pos.y, pos.z);
        bolt.setVisualOnly(true); // без поджогов и урона по миру — урон наносим сами
        level.addFreshEntity(bolt);
    }

    @Override
    protected int glyphModel() {
        return Arcane.GLYPH_STORM;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareMain() {
        return ParticleTypes.ELECTRIC_SPARK;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareAccent() {
        return ParticleTypes.CLOUD;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, c, 25, 0.4, 0.4);
        Fx.particles(level, ParticleTypes.CLOUD, c, 6, 0.3, 0.05);
        Fx.sound(level, c, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.4F, 1.8F);

        if (attacker instanceof Player player && level.random.nextFloat() < 0.2F) {
            spawnBolt(level, target.position());
            Visual.lightning(level, c.add(0.0, 3.0, 0.0), c);
            Fx.shake(level, c, 16.0, 1.2F, 6);
            Fx.magic(player, target, 5.0F);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
        }
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, h.x, h.y, h.z, Fx.n(2), 0.2, 0.3, 0.2, 0.2);
        if (level.random.nextInt(4) == 0) {
            level.sendParticles(ParticleTypes.CLOUD, h.x, h.y, h.z, Fx.n(1), 0.1, 0.1, 0.1, 0.01);
        }
    }

    /** В руке: небольшое ускорение. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, true, false, true));
    }
}
