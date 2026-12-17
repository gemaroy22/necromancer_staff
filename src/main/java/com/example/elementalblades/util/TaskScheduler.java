package com.example.elementalblades.util;

import com.example.elementalblades.ElementalBlades;
import com.mojang.logging.LogUtils;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Мини-планировщик отложенных задач (в тиках сервера).
 * На нём построены все анимированные умения: волны, метеор, смерч, чёрная дыра.
 */
@Mod.EventBusSubscriber(modid = ElementalBlades.MODID)
public final class TaskScheduler {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final class Task {
        int ticksLeft;
        final Runnable action;

        Task(int ticksLeft, Runnable action) {
            this.ticksLeft = ticksLeft;
            this.action = action;
        }
    }

    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Task> ADDED = new ArrayList<>();

    private TaskScheduler() {
    }

    /** Выполнить задачу через delay тиков. */
    public static void schedule(int delay, Runnable action) {
        ADDED.add(new Task(Math.max(delay, 0), action));
    }

    /** Выполнить action(i) для i = 0..count-1 с шагом interval тиков. */
    public static void repeat(int count, int interval, IntConsumer action) {
        for (int i = 0; i < count; i++) {
            final int index = i;
            schedule(i * interval, () -> action.accept(index));
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!ADDED.isEmpty()) {
            TASKS.addAll(ADDED);
            ADDED.clear();
        }
        if (TASKS.isEmpty()) {
            return;
        }

        List<Runnable> due = new ArrayList<>();
        Iterator<Task> iterator = TASKS.iterator();
        while (iterator.hasNext()) {
            Task task = iterator.next();
            if (task.ticksLeft-- <= 0) {
                due.add(task.action);
                iterator.remove();
            }
        }
        for (Runnable action : due) {
            try {
                action.run();
            } catch (Exception e) {
                LOGGER.error("Elemental Blades: scheduled task failed", e);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        TASKS.clear();
        ADDED.clear();
    }
}
