package com.fretoptim.common;

import java.util.List;

/** Format unique des erreurs de l'API (CONCEPTION.md, section 8). */
public record ErrorResponse(String code, String message, List<FieldError> details) {

    public ErrorResponse(String code, String message) {
        this(code, message, List.of());
    }

    /** Erreur portant sur un champ précis de la requête. */
    public record FieldError(String champ, String message) {
    }
}
