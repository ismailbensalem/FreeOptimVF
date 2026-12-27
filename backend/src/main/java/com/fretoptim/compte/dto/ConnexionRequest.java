package com.fretoptim.compte.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConnexionRequest(
        @NotBlank(message = "L'e-mail est obligatoire.")
        @Size(max = 254, message = "254 caractères maximum.")
        String email,

        @NotBlank(message = "Le mot de passe est obligatoire.")
        @Size(max = 128, message = "128 caractères maximum.")
        String motDePasse
) {
}
