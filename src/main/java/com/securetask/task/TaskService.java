package com.securetask.task;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Service;

/**
 * Logique metier. Stockage en memoire (pas de base de donnees)
 * pour garder le projet centre sur le pipeline DevSecOps.
 */
@Service
public class TaskService {

    private final Map<Long, Task> tasks = new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);

    public List<Task> findAll() {
        return tasks.values().stream()
                .sorted(Comparator.comparingLong(Task::id))
                .toList();
    }

    public Task findById(long id) {
        Task task = tasks.get(id);
        if (task == null) {
            throw new TaskNotFoundException(id);
        }
        return task;
    }

    public Task create(TaskRequest request) {
        long id = nextId.getAndIncrement();
        Task task = new Task(id, request.title(), request.description(), request.done());
        tasks.put(id, task);
        return task;
    }

    public Task update(long id, TaskRequest request) {
        findById(id);
        Task updated = new Task(id, request.title(), request.description(), request.done());
        tasks.put(id, updated);
        return updated;
    }

    public void delete(long id) {
        if (tasks.remove(id) == null) {
            throw new TaskNotFoundException(id);
        }
    }
}
