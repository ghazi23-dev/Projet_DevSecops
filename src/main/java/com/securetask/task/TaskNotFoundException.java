package com.securetask.task;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Levee quand une tache n'existe pas : Spring la traduit en reponse HTTP 404. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class TaskNotFoundException extends RuntimeException {

    public TaskNotFoundException(long id) {
        super("Tache " + id + " introuvable");
    }
}
