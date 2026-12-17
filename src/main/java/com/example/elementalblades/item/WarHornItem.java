package com.example.elementalblades.item;

import com.example.elementalblades.util.Arcane;
import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.Summons;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Боевой духовой рог: Звуковая волна, Рёв, Боевой клич.
 * Z — прямая звуковая волна как у вардена, X — рёв с мощным отбрасыванием, C — усиление союзников и себя.
 */
public class WarHornItem extends ElementalSwordItem {
    private static final int COLOR = 0xE04A3C;
    private static final UUID CRY_ARMOR = UUID.fromString("5c1f7a52-6d0e-4b8a-9c33-1f2a7e4d9b01");
    private static final UUID CRY_TOUGH = UUID.fromString("5c1f7a52-6d0e-4b8a-9c33-1f2a7e4d9b02");
    /** Когда заканчивается боевой клич у конкретного существа (игровое время). */
    private static final Map<UUID, Long> CRY_END = new HashMap<>();

    public WarHornItem(Properties properties) {
        super(properties, 2, -2.6F, COLOR, new int[] {100, 260, 700});
    }

    private static Vector3f flat(float size) {
        return new Vector3f(size, 1.0F, size);
    }

    // ------------------------------------------------------------------ 1. Звуковая волна

    /** Звуковая волна: узкий луч вперёд на 18 блоков, как удар вардена. Игнорирует броню, сильно толкает. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        final Vec3 eye = player.getEyePosition();
        final Vec3 look = player.getLookAngle();
        final double range = 18.0;
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        final double len = hit.getType() == HitResult.Type.MISS ? range : Math.max(2.0, hit.getLocation().distanceTo(eye) - 0.2);
        final Vec3 start = eye.add(look.scale(0.9)).add(0.0, -0.3, 0.0);

        Fx.sound(level, eye, SoundEvents.WARDEN_SONIC_CHARGE, 1.4F, 1.3F);
        Fx.sound(level, eye, SoundEvents.WARDEN_SONIC_BOOM, 1.8F, 1.0F);
        Fx.sound(level, eye, SoundEvents.ENDER_DRAGON_GROWL, 0.6F, 1.6F);
        Fx.screenFx(level, eye, 16.0, 0.8F, 8, Fx.argb(40, 255, 90, 70), 6);

        // 3D: ряд расширяющихся колец вдоль луча, сфера звука у рога
        Arcane.impact(level, start, 3.5F, COLOR);
        final Quaternionf facing = Arcane.orient(look, 0.0F);
        int rings = (int) (len / 2.0);
        for (int k = 0; k < rings; k++) {
            final Vec3 pos = start.add(look.scale(1.0 + k * 2.0));
            final float size = 1.6F + k * 0.18F;
            final int color = k % 2 == 0 ? COLOR : Arcane.light(COLOR);
            TaskScheduler.schedule(k, () -> {
                Visual ring = Visual.sprite(level, Arcane.RING, color, pos, flat(size * 0.5F), facing);
                ring.animate(Vec3.ZERO, flat(size * 2.2F), facing, 6);
                TaskScheduler.schedule(7, () -> ring.shrinkAndRemove(3));
            });
        }
        // частицы настоящей звуковой волны вардена
        for (int k = 0; k <= (int) (len / 1.5); k++) {
            final Vec3 pos = start.add(look.scale(k * 1.5));
            TaskScheduler.schedule(k / 2, () -> {
                level.sendParticles(ParticleTypes.SONIC_BOOM, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
                level.sendParticles(ParticleTypes.NOTE, pos.x, pos.y + 0.2, pos.z, Fx.n(2), 0.4, 0.3, 0.4, 0.0);
            });
        }
        Fx.line(level, ParticleTypes.CRIT, start, start.add(look.scale(len)), 1.0);

        // урон: все, кого задевает луч; ближние получают удар раньше дальних
        final AABB box = new AABB(start, start.add(look.scale(len))).inflate(2.5);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, t -> Fx.isValidTarget(player, t))) {
            Vec3 c = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
            double along = c.subtract(start).dot(look);
            if (along < -0.5 || along > len + 0.5) {
                continue;
            }
            double side = c.subtract(start.add(look.scale(along))).length();
            if (side > 1.7 + e.getBbWidth() * 0.5) {
                continue;
            }
            TaskScheduler.schedule((int) Math.max(0.0, along / 3.0), () -> {
                if (!e.isAlive()) {
                    return;
                }
                Fx.sonic(player, e, 14.0F);
                Fx.launch(e, new Vec3(look.x * 1.5, 0.35, look.z * 1.5));
                Fx.particles(level, ParticleTypes.SONIC_BOOM, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 1, 0.0, 0.0);
            });
        }
        return true;
    }

    // ------------------------------------------------------------------ 2. Рёв

    /** Рёв: короткий вдох, затем взрывной рёв отбрасывает всех врагов вокруг на большое расстояние. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final Vec3 first = player.position();
        final double radius = 11.0;

        Fx.sound(level, first, SoundEvents.WARDEN_SONIC_CHARGE, 1.6F, 0.8F);
        Fx.sound(level, first, SoundEvents.RAVAGER_ROAR, 1.2F, 0.7F);
        // вдох: кольца сжимаются к игроку
        Arcane.ring(level, first.add(0.0, 0.1, 0.0), 12.0F, 1.5F, Arcane.light(COLOR), 6);
        Arcane.ring(level, first.add(0.0, 1.0, 0.0), 9.0F, 1.0F, COLOR, 6);
        Arcane.groundSeal(level, first, 7.5F, COLOR, Arcane.GLYPH_HORN, Arcane.STAR, 40);

        TaskScheduler.schedule(6, () -> {
            final Vec3 c = player.isAlive() ? player.position() : first;
            Fx.sound(level, c, SoundEvents.WARDEN_ROAR, 2.0F, 0.9F);
            Fx.sound(level, c, SoundEvents.ENDER_DRAGON_GROWL, 1.6F, 0.7F);
            Fx.sound(level, c, SoundEvents.GENERIC_EXPLODE, 1.4F, 0.8F);
            Fx.sound(level, c, SoundEvents.WARDEN_SONIC_BOOM, 1.6F, 0.7F);
            Fx.screenFx(level, c, 40.0, 2.6F, 16, Fx.argb(80, 255, 80, 60), 10);

            Arcane.impact(level, c.add(0.0, 0.1, 0.0), 12.0F, COLOR);
            Arcane.shockSphere(level, c.add(0.0, 1.0, 0.0), 1.5F, 22.0F, COLOR, 9);
            for (int w = 0; w < 4; w++) {
                final int idx = w;
                TaskScheduler.schedule(w * 2, () ->
                        Arcane.ring(level, c.add(0.0, 0.1 + idx * 0.4, 0.0), 1.5F, 25.0F, idx % 2 == 0 ? COLOR : Arcane.light(COLOR), 9));
            }
            Arcane.vortex(level, c, 5.0F, 4.0F, COLOR, 20);

            TaskScheduler.repeat(8, 1, i -> {
                if (i % 2 == 0) {
                    Fx.ring(level, ParticleTypes.SONIC_BOOM, c.add(0.0, 1.0, 0.0), 1.5 + i * 1.3, 4 + i, 0.0);
                }
                Fx.ring(level, ParticleTypes.CLOUD, c.add(0.0, 0.3, 0.0), 1.0 + i * 1.3, 28 + i * 6, 0.1);
                Fx.ring(level, ParticleTypes.NOTE, c.add(0.0, 1.4, 0.0), 1.2 + i * 1.2, 10 + i * 2, 0.0);
            });

            for (LivingEntity e : Fx.enemiesAround(level, player, c, radius)) {
                Fx.magic(player, e, 7.0F);
                Vec3 away = e.position().subtract(c);
                away = new Vec3(away.x, 0.0, away.z);
                if (away.lengthSqr() < 1.0E-4) {
                    double a = level.random.nextDouble() * Math.PI * 2.0;
                    away = new Vec3(Math.cos(a), 0.0, Math.sin(a));
                }
                double falloff = 1.0 - Math.min(1.0, e.distanceTo(player) / (radius + 2.0)) * 0.35;
                Fx.launch(e, away.normalize().scale(2.7 * falloff).add(0.0, 0.8, 0.0));
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ 3. Боевой клич

    /** Боевой клич: игрок, его союзники-игроки и призванные в радиусе 14 блоков получают силу, скорость и броню на 20 секунд. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final Vec3 c = player.position();
        final double radius = 14.0;
        final int duration = 400;

        Fx.sound(level, c, SoundEvents.WARDEN_ROAR, 1.4F, 1.3F);
        Fx.sound(level, c, SoundEvents.BEACON_ACTIVATE, 1.5F, 1.2F);
        Fx.sound(level, c, SoundEvents.BELL_BLOCK, 1.5F, 0.7F);
        Fx.sound(level, c, SoundEvents.PLAYER_LEVELUP, 1.2F, 0.7F);
        Fx.screenFx(level, c, 30.0, 0.8F, 8, Fx.argb(70, 255, 190, 80), 12);

        // 3D: большая печать, столб света, расходящиеся волны
        Arcane.groundSeal(level, c, 9.0F, COLOR, Arcane.GLYPH_HORN, Arcane.WEB, 44);
        Arcane.skySeal(level, c, 7.0F, 5.0F, Arcane.light(COLOR), 30);
        Arcane.pillar(level, c, 20.0F, 4.0F, COLOR, 30);
        Arcane.impact(level, c.add(0.0, 0.1, 0.0), 8.0F, COLOR);
        Arcane.shockSphere(level, c.add(0.0, 1.0, 0.0), 1.0F, 18.0F, Arcane.light(COLOR), 10);
        for (int w = 0; w < 3; w++) {
            final int idx = w;
            TaskScheduler.schedule(w * 3, () ->
                    Arcane.ring(level, c.add(0.0, 0.1, 0.0), 1.0F, 28.0F, idx % 2 == 0 ? COLOR : Arcane.light(COLOR), 10));
        }
        Fx.ring(level, ParticleTypes.NOTE, c.add(0.0, 1.0, 0.0), 5.0, 40, 0.0);

        final AABB box = new AABB(c.x - radius, c.y - radius, c.z - radius, c.x + radius, c.y + radius, c.z + radius);
        final List<LivingEntity> targets = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                t -> t.isAlive() && !t.isSpectator() && t.distanceToSqr(c) <= radius * radius)) {
            if (e instanceof Player || Summons.isSummonOf(player, e)) {
                targets.add(e);
            }
        }
        int shown = 0;
        for (LivingEntity e : targets) {
            e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, duration, 1));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, duration, 1));
            grantArmor(level, e, duration);
            if (shown++ < 12) {
                Vec3 p = e.position();
                Arcane.ring(level, p.add(0.0, 0.1, 0.0), 0.6F, 3.4F, COLOR, 10);
                Arcane.pillar(level, p, 6.0F, 1.6F, Arcane.light(COLOR), 18);
                Fx.column(level, ParticleTypes.END_ROD, p, 2.4, 0.5, 18);
                Fx.particles(level, ParticleTypes.NOTE, p.add(0.0, 2.1, 0.0), 6, 0.4, 0.0);
                Fx.sound(level, p, SoundEvents.ARMOR_EQUIP_NETHERITE, 1.0F, 0.9F);
            }
        }
        return true;
    }

    /** Временная броня и стойкость; повторный клич продлевает срок. */
    private static void grantArmor(ServerLevel level, LivingEntity e, int duration) {
        AttributeInstance armor = e.getAttribute(Attributes.ARMOR);
        AttributeInstance tough = e.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if (armor == null || tough == null) {
            return;
        }
        armor.removeModifier(CRY_ARMOR);
        tough.removeModifier(CRY_TOUGH);
        armor.addTransientModifier(new AttributeModifier(CRY_ARMOR, "war_cry_armor", 6.0, AttributeModifier.Operation.ADDITION));
        tough.addTransientModifier(new AttributeModifier(CRY_TOUGH, "war_cry_toughness", 2.0, AttributeModifier.Operation.ADDITION));
        final long end = level.getGameTime() + duration;
        final UUID id = e.getUUID();
        CRY_END.put(id, end);
        TaskScheduler.schedule(duration + 2, () -> {
            Long stored = CRY_END.get(id);
            if (stored != null && stored <= level.getGameTime()) {
                CRY_END.remove(id);
                AttributeInstance a = e.getAttribute(Attributes.ARMOR);
                AttributeInstance t = e.getAttribute(Attributes.ARMOR_TOUGHNESS);
                if (a != null) {
                    a.removeModifier(CRY_ARMOR);
                }
                if (t != null) {
                    t.removeModifier(CRY_TOUGH);
                }
            }
        });
    }

    // ------------------------------------------------------------------ оформление и пассивки

    @Override
    protected int glyphModel() {
        return Arcane.GLYPH_HORN;
    }

    @Override
    protected ParticleOptions flareMain() {
        return ParticleTypes.NOTE;
    }

    @Override
    protected ParticleOptions flareAccent() {
        return ParticleTypes.CRIT;
    }

    /** Удар рогом: отталкивает и ослабляет цель. */
    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        Vec3 away = target.position().subtract(attacker.position());
        away = new Vec3(away.x, 0.0, away.z);
        if (away.lengthSqr() > 1.0E-4) {
            Fx.launch(target, away.normalize().scale(0.9).add(0.0, 0.2, 0.0));
        }
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.NOTE, c, 6, 0.4, 0.0);
        Fx.particles(level, ParticleTypes.CRIT, c, 14, 0.4, 0.3);
        Fx.sound(level, c, SoundEvents.ANVIL_LAND, 0.4F, 1.7F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.NOTE, h.x, h.y + 0.2, h.z, 1, 0.15, 0.15, 0.15, 1.0);
        if (level.random.nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.CRIT, h.x, h.y, h.z, Fx.n(2), 0.15, 0.15, 0.15, 0.1);
        }
    }

    /** В руке: лёгкое ускорение. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, true, false, true));
    }
}
