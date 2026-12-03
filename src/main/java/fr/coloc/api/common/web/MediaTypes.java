package fr.coloc.api.common.web;

/** Types de contenu propres à l'API, absents de {@link org.springframework.http.MediaType}. */
public final class MediaTypes {

    /** JSON Merge Patch (RFC 7396), corps des routes {@code PATCH}. */
    public static final String MERGE_PATCH_JSON = "application/merge-patch+json";

    private MediaTypes() {}
}
