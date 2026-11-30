package com.securetask.task;

/** Une tache telle qu'elle est stockee et renvoyee par l'API. */
public record Task(long id, String title, String description, boolean done) {
}
