package com.securetask.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Donnees envoyees par le client pour creer ou modifier une tache.
 * Securite : on valide toute entree utilisateur avant de l'utiliser.
 */
public record TaskRequest(
        @NotBlank @Size(max = 100) String title,
        @Size(max = 500) String description,
        Boolean done) {

    /** "done" est optionnel : absent = tache non terminee. */
    public TaskRequest {
        done = Boolean.TRUE.equals(done);
    }
}
