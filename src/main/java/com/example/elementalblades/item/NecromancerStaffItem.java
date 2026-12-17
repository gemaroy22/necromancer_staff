package com.example.elementalblades.item;

import com.example.elementalblades.util.Arcane;
import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.Summons;
import com.example.elementalblades.util.TaskScheduler;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Посох некроманта: Костяной отряд, Орда мертвецов, Страж смерти.
 * Главная сила посоха — призванная нежить: она сражается на твоей стороне и не трогает тебя.
 */
public class NecromancerStaffItem extends ElementalSwordItem {
    private static final int COLOR = 0x45F0C8;
    /** Время жизни призванных: 30 / 25 / 25 секунд. */
    private static final int LIFE_SKELETONS = 600;
    private static final int LIFE_HORDE = 500;
    private static final int LIFE_GUARD = 500;

    public NecromancerStaffItem(Properties properties) {
        super(properties, 2, -2.6F, COLOR, new int[] {160, 380, 600});
    }

    /** Враги вокруг точки: без игроков (посох некроманта не вредит другим игрокам). */
    private static List<LivingEntity> foes(ServerLevel level, Player player, Vec3 center, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : Fx.enemiesAround(level, player, center, radius)) {
            if (!(e instanceof Player)) {
                out.add(e);
            }
        }
        return out;
    }

    /** Общая вспышка появления: малая печать, столб души и кристаллы. */
    private static void arrival(ServerLevel level, Vec3 pos, float size) {
        Arcane.groundSeal(level, pos, size * 0.55F, COLOR, Arcane.GLYPH_NECRO, Arcane.SEAL, 24);
        Arcane.pillar(level, pos, size * 2.0F, size * 0.6F, COLOR, 12);
        Arcane.impact(level, pos, size, COLOR);
        Arcane.crystalBurst(level, pos, 3, size * 0.15F, size * 0.4F, size * 0.3F, size * 0.6F, COLOR, 18);
        Fx.particles(level, ParticleTypes.SOUL, pos.add(0.0, 1.0, 0.0), 16, 0.4, 0.08);
        Fx.particles(level, ParticleTypes.SOUL_FIRE_FLAME, pos.add(0.0, 0.6, 0.0), 14, 0.4, 0.06);
        Fx.sound(level, pos, SoundEvents.SOUL_ESCAPE, 1.0F, 0.8F);
    }

    // ------------------------------------------------------------------ 1. Костяной отряд

    /** Костяной отряд: три скелета-лучника с усиленными луками на 30 секунд. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        final Vec3 look = player.getLookAngle();
        Vec3 flatRaw = new Vec3(look.x, 0.0, look.z).normalize();
        final Vec3 flat = flatRaw.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flatRaw;
        final Vec3 feet = player.position();

        Fx.sound(level, feet, SoundEvents.SKELETON_AMBIENT, 1.4F, 0.6F);
        Fx.sound(level, feet, SoundEvents.WITHER_SKELETON_AMBIENT, 1.0F, 0.7F);
        Fx.screenFx(level, feet, 14.0, 0.6F, 8, Fx.argb(45, 69, 240, 200), 6);
        Arcane.ring(level, feet, 1.5F, 12.0F, COLOR, 8);

        for (int k = 0; k < 3; k++) {
            final Vec3 pos = Arcane.ground(level, feet.add(flat.yRot((float) ((k - 1) * 0.75)).scale(3.4)));
            TaskScheduler.schedule(k * 3, () -> arrival(level, pos, 3.6F));
            TaskScheduler.schedule(k * 3 + 6, () -> Summons.spawn(level, player, EntityType.SKELETON, pos, LIFE_SKELETONS, s -> {
                ItemStack bow = new ItemStack(Items.BOW);
                bow.enchant(Enchantments.POWER_ARROWS, 3);
                s.setItemSlot(EquipmentSlot.MAINHAND, bow);
                Summons.setAttribute(s, Attributes.MAX_HEALTH, 26.0);
                s.setHealth(26.0F);
            }));
        }
        return true;
    }

    // ------------------------------------------------------------------ 2. Орда мертвецов

    /** Орда мертвецов: в точке прицела из земли встают четыре бойца (зомби и хаски) с железными мечами. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final Vec3 target = Arcane.ground(level, Fx.rayTarget(player, 22.0));

        Fx.sound(level, target, SoundEvents.ZOMBIE_AMBIENT, 1.5F, 0.5F);
        Fx.sound(level, target, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.0F, 0.7F);
        Fx.sound(level, target, SoundEvents.WITHER_AMBIENT, 0.8F, 0.6F);
        Fx.screenFx(level, target, 22.0, 0.8F, 10, Fx.argb(45, 69, 240, 200), 6);

        // 3D: большая печать-паутина, звёздное небо над ней и вихрь душ
        Arcane.groundSeal(level, target, 6.2F, COLOR, Arcane.GLYPH_NECRO, Arcane.WEB, 44);
        Arcane.skySeal(level, target, 7.0F, 4.6F, COLOR, 40);
        Arcane.vortex(level, target, 5.0F, 4.0F, COLOR, 30);
        Arcane.impact(level, target, 8.0F, COLOR);
        Arcane.ring(level, target, 2.0F, 14.0F, COLOR, 9);

        // враги в круге оглушены и отброшены
        for (LivingEntity e : foes(level, player, target, 5.0)) {
            Fx.magic(player, e, 3.0F);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2));
        }

        for (int k = 0; k < 4; k++) {
            final double a = k * Math.PI / 2.0 + 0.4;
            final Vec3 pos = Arcane.ground(level, target.add(Math.cos(a) * 2.4, 0.0, Math.sin(a) * 2.4));
            final boolean husk = k % 2 == 1;
            TaskScheduler.schedule(8 + k * 3, () -> arrival(level, pos, 3.4F));
            TaskScheduler.schedule(14 + k * 3, () -> {
                if (husk) {
                    Summons.spawn(level, player, EntityType.HUSK, pos, LIFE_HORDE, NecromancerStaffItem::soldier);
                } else {
                    Summons.spawn(level, player, EntityType.ZOMBIE, pos, LIFE_HORDE, NecromancerStaffItem::soldier);
                }
            });
        }
        return true;
    }

    private static void soldier(Zombie z) {
        z.setBaby(false);
        z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        Summons.setAttribute(z, Attributes.MAX_HEALTH, 30.0);
        Summons.setAttribute(z, Attributes.ATTACK_DAMAGE, 6.0);
        Summons.setAttribute(z, Attributes.MOVEMENT_SPEED, 0.29);
        z.setHealth(30.0F);
    }

    // ------------------------------------------------------------------ 3. Страж смерти

    /** Страж смерти: волна душ жжёт врагов вокруг и лечит тебя, появляется иссушитель-страж, вся нежить усиливается. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final Vec3 center = player.position();
        final Vec3 look = player.getLookAngle();
        Vec3 flatRaw = new Vec3(look.x, 0.0, look.z).normalize();
        final Vec3 flat = flatRaw.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flatRaw;
        final Vec3 guardPos = Arcane.ground(level, center.add(flat.scale(2.8)));
        final double radius = 8.0;

        Fx.sound(level, center, SoundEvents.WITHER_SPAWN, 0.9F, 1.4F);
        Fx.sound(level, center, SoundEvents.SOUL_ESCAPE, 1.5F, 0.6F);
        Fx.sound(level, center, SoundEvents.WITHER_SKELETON_AMBIENT, 1.3F, 0.5F);
        Fx.screenFx(level, center, 26.0, 1.4F, 12, Fx.argb(70, 69, 240, 200), 8);

        // 3D: огромная печать, небесная печать, столб, вихрь, шар душ над головой
        Arcane.groundSeal(level, center, 8.4F, COLOR, Arcane.GLYPH_NECRO, Arcane.STAR, 40);
        Arcane.skySeal(level, center, 9.0F, 6.0F, COLOR, 40);
        Arcane.pillar(level, center, 12.0F, 3.4F, COLOR, 18);
        Arcane.vortex(level, center, 7.0F, 5.0F, COLOR, 24);
        Arcane.orb(level, center.add(0.0, 3.6, 0.0), 2.4F, Arcane.light(COLOR), 22);
        Arcane.impact(level, center, 11.0F, COLOR);
        Arcane.ring(level, center, 2.0F, (float) (radius * 2.0), COLOR, 8);
        Arcane.ring(level, center, 1.0F, (float) (radius * 2.8), Arcane.light(COLOR), 12);
        Arcane.crystalBurst(level, center, 9, 2.0F, (float) (radius * 0.9), 1.6F, 3.4F, COLOR, 28);

        // волна душ: урон, иссушение и лечение владельца
        int hits = 0;
        for (LivingEntity e : foes(level, player, center.add(0.0, 1.0, 0.0), radius)) {
            Fx.magic(player, e, 7.0F);
            e.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
            Fx.launch(e, new Vec3(0.0, 0.6, 0.0));
            Fx.particles(level, ParticleTypes.SOUL, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 14, 0.4, 0.08);
            if (hits < 5) {
                player.heal(2.0F);
            }
            hits++;
        }

        // страж появляется чуть позже и усиливает всех призванных
        TaskScheduler.schedule(8, () -> arrival(level, guardPos, 4.4F));
        TaskScheduler.schedule(14, () -> {
            Summons.spawn(level, player, EntityType.WITHER_SKELETON, guardPos, LIFE_GUARD, g -> {
                g.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
                Summons.setAttribute(g, Attributes.MAX_HEALTH, 60.0);
                Summons.setAttribute(g, Attributes.ATTACK_DAMAGE, 9.0);
                g.setHealth(60.0F);
                g.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, LIFE_GUARD, 1, false, false));
            });
            Summons.buff(player, 300);
            Fx.sound(level, guardPos, SoundEvents.WITHER_SKELETON_AMBIENT, 1.4F, 0.6F);
        });
        return true;
    }

    // ------------------------------------------------------------------ пассивки

    @Override
    protected int glyphModel() {
        return Arcane.GLYPH_NECRO;
    }

    @Override
    protected ParticleOptions flareMain() {
        return ParticleTypes.SOUL_FIRE_FLAME;
    }

    @Override
    protected ParticleOptions flareAccent() {
        return ParticleTypes.SOUL;
    }

    /** Удар: иссушение и немного жизни владельцу. */
    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        if (target instanceof Player) {
            return;
        }
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
        attacker.heal(1.0F);
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.SOUL, c, 14, 0.4, 0.06);
        Fx.particles(level, ParticleTypes.SOUL_FIRE_FLAME, c, 10, 0.4, 0.04);
        Fx.sound(level, c, SoundEvents.SOUL_ESCAPE, 0.8F, 1.1F);
        Fx.sound(level, c, SoundEvents.SKELETON_HURT, 0.7F, 0.7F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, h.x, h.y + 0.2, h.z, Fx.n(2), 0.15, 0.25, 0.15, 0.01);
        if (level.random.nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.SOUL, h.x, h.y + 0.3, h.z, Fx.n(1), 0.2, 0.2, 0.2, 0.02);
        }
    }

    /** В руке: ночное зрение. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 320, 0, true, false, false));
    }
}
