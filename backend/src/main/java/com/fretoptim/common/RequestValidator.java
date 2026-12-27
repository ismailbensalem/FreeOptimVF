package com.fretoptim.common;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Validation Bean Validation explicite des DTO reçus.
 * Les erreurs sont renvoyées au format commun (400, code VALIDATION, une entrée par champ).
 */
@ApplicationScoped
public class RequestValidator {

    @Inject
    Validator validator;

    public <T> T valider(T dto) {
        if (dto == null) {
            throw ApiException.badRequest("CORPS_MANQUANT", "Le corps de la requête est obligatoire.");
        }
        Set<ConstraintViolation<T>> violations = validator.validate(dto);
        if (!violations.isEmpty()) {
            List<ErrorResponse.FieldError> details = violations.stream()
                    .map(v -> new ErrorResponse.FieldError(v.getPropertyPath().toString(), v.getMessage()))
                    .sorted(Comparator.comparing(ErrorResponse.FieldError::champ))
                    .toList();
            throw ApiException.validation(details);
        }
        return dto;
    }
}
