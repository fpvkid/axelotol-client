package axelotol.util.math;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import axelotol.modules.module.ModuleStructure;

import java.util.PriorityQueue;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class TaskProcessor<T> {
    public int tickCounter = 0;
    public PriorityQueue<Task<T>> activeTasks = new PriorityQueue<>((r1, r2) -> Integer.compare(r2.priority, r1.priority));

    public void tick(int deltaTime) {
        tickCounter += deltaTime;
        activeTasks.removeIf(t -> {
            t.expiresIn -= deltaTime;
            return t.expiresIn <= 0 || !t.provider.isState();
        });
    }

    public void addTask(Task<T> task) {
        activeTasks.removeIf(r -> r.provider.equals(task.provider));
        this.activeTasks.add(task);
    }

    public void removeTasks(ModuleStructure provider) {
        activeTasks.removeIf(task -> task.provider == provider);
    }

    private void pruneExpired() {
        while (!activeTasks.isEmpty() && (activeTasks.peek() == null || activeTasks.peek().expiresIn <= 0 || !activeTasks.peek().provider.isState())) {
            activeTasks.poll();
        }
    }

    public T fetchActiveTaskValue() {
        pruneExpired();
        return activeTasks.isEmpty() ? null : activeTasks.peek().value;
    }

    public ModuleStructure fetchActiveProvider() {
        pruneExpired();
        return activeTasks.isEmpty() ? null : activeTasks.peek().provider;
    }

    @ToString
    @FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
    @AllArgsConstructor
    public static class Task<T> {
        @NonFinal
        int expiresIn;
        int priority;
        ModuleStructure provider;
        T value;
    }
}
