package fr.coloc.api.task;

import com.fasterxml.jackson.annotation.JsonValue;

/** Fréquence de réinitialisation / réassignation d'une tâche. */
public enum Recurrence {
    QUOTIDIEN("quotidien"),
    HEBDO("hebdo"),
    BI_HEBDO("bi-hebdo"),
    MENSUEL("mensuel"),
    TRI_MENSUEL("tri-mensuel"),
    /** Valeur de test : jamais planifiée. */
    TEST("test");

    private final String value;

    Recurrence(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }
}
