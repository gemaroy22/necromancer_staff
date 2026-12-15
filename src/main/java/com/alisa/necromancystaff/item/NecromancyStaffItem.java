package com.alisa.necromancystaff.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

public class NecromancyStaffItem extends Item {
    private static final int COOLDOWN_TICKS = 600; // 30 секунд
    private static final int SQUAD_SIZE = 4;

    public NecromancyStaffItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide) {
            ServerLevel serverLevel = (ServerLevel) level;
            boolean summonSkeletons = player.isShiftKeyDown();

            for (int i = 0; i < SQUAD_SIZE; i++) {
                double angle = level.random.nextDouble() * Math.PI * 2;
                double radius = 2.0 + level.random.nextDouble() * 1.5;
                double x = player.getX() + Math.cos(angle) * radius;
                double z = player.getZ() + Math.sin(angle) * radius;

                int bx = (int) Math.floor(x);
                int bz = (int) Math.floor(z);
                int y = serverLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);

                Monster mob;
                if (summonSkeletons) {
                    mob = new Skeleton(net.minecraft.world.entity.EntityType.SKELETON, level);
                } else {
                    mob = new Zombie(level);
                }

                mob.moveTo(x, y, z, level.random.nextFloat() * 360.0F, 0.0F);
                mob.setGlowingTag(true);
                mob.finalizeSpawn(serverLevel,
                        level.getCurrentDifficultyAt(mob.blockPosition()),
                        MobSpawnType.MOB_SUMMONED, null, null);
                serverLevel.addFreshEntity(mob);
            }

            serverLevel.sendParticles(ParticleTypes.SOUL,
                    player.getX(), player.getY() + 1.0, player.getZ(),
                    24, 1.0, 0.5, 1.0, 0.05);

            level.playSound(null, player.blockPosition(),
                    SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 0.6F);

            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            }
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }

        player.swing(hand, true);
        return InteractionResultHolder.sidedSuccess(level.isClientSide);
    }
}
