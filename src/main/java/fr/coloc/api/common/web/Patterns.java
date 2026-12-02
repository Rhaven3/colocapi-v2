package fr.coloc.api.common.web;

/** Expressions régulières partagées par les validations ({@code @Pattern}) des requêtes. */
public final class Patterns {

    /**
     * Au moins un caractère non blanc. Pour un champ facultatif d'un {@code PATCH} : {@code @NotBlank} refuserait
     * aussi un champ absent, alors que {@code @Pattern} ignore une valeur {@code null}.
     */
    public static final String NOT_BLANK = ".*\\S.*";

    private Patterns() {}
}
