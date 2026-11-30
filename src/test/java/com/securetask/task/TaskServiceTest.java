package com.securetask.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests unitaires : on teste la logique metier seule, sans serveur web. */
class TaskServiceTest {

    private TaskService service;

    @BeforeEach
    void setUp() {
        service = new TaskService();
    }

    @Test
    void createAssignsIncrementalIds() {
        Task first = service.create(new TaskRequest("Ecrire le Dockerfile", null, false));
        Task second = service.create(new TaskRequest("Configurer SonarCloud", null, false));

        assertThat(first.id()).isEqualTo(1);
        assertThat(second.id()).isEqualTo(2);
        assertThat(service.findAll()).containsExactly(first, second);
    }

    @Test
    void updateReplacesExistingTask() {
        Task created = service.create(new TaskRequest("Ajouter Trivy", null, false));

        Task updated = service.update(created.id(), new TaskRequest("Ajouter Trivy", "scan image", true));

        assertThat(updated.done()).isTrue();
        assertThat(service.findById(created.id())).isEqualTo(updated);
    }

    @Test
    void deleteRemovesTask() {
        Task created = service.create(new TaskRequest("Supprimer moi", null, false));

        service.delete(created.id());

        assertThat(service.findAll()).isEmpty();
    }

    @Test
    void unknownIdThrowsNotFound() {
        assertThatThrownBy(() -> service.findById(42)).isInstanceOf(TaskNotFoundException.class);
        assertThatThrownBy(() -> service.update(42, new TaskRequest("x", null, false)))
                .isInstanceOf(TaskNotFoundException.class);
        assertThatThrownBy(() -> service.delete(42)).isInstanceOf(TaskNotFoundException.class);
    }
}
