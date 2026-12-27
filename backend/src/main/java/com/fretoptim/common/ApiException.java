package com.fretoptim.common;

import jakarta.ejb.ApplicationException;

import java.util.List;

/**
 * Erreur métier ou d'accès traduite en réponse HTTP JSON par {@link ApiExceptionMapper}.
 * rollback = true : la transaction JTA en cours est annulée ; l'exception n'est pas
 * enveloppée dans une EJBException.
 */
@ApplicationException(rollback = true)
public class ApiException extends RuntimeException {

    private final int status;
    private final String code;
    private final List<ErrorResponse.FieldError> details;

    public ApiException(int status, String code, String message, List<ErrorResponse.FieldError> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details == null ? List.of() : List.copyOf(details);
    }

    public static ApiException badRequest(String code, String message) {
        return new ApiException(400, code, message, null);
    }

    public static ApiException validation(List<ErrorResponse.FieldError> details) {
        return new ApiException(400, "VALIDATION", "Certaines données sont invalides.", details);
    }

    public static ApiException unauthorized(String code, String message) {
        return new ApiException(401, code, message, null);
    }

    public static ApiException forbidden(String code, String message) {
        return new ApiException(403, code, message, null);
    }

    public static ApiException notFound(String message) {
        return new ApiException(404, "INTROUVABLE", message, null);
    }

    public static ApiException conflict(String code, String message) {
        return new ApiException(409, code, message, null);
    }

    public int getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public List<ErrorResponse.FieldError> getDetails() {
        return details;
    }

    public ErrorResponse toErrorResponse() {
        return new ErrorResponse(code, getMessage(), details);
    }
}
