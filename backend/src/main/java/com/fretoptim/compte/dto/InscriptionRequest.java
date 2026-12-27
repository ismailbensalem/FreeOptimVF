package com.fretoptim.compte.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Inscription d'une entreprise (chargeur ou transporteur) et de son premier utilisateur.
 * Le type ADMIN n'est pas accepté : personne ne peut s'inscrire comme administrateur.
 */
public record InscriptionRequest(
        @NotNull(message = "Le type d'entreprise est obligatoire.")
        @Pattern(regexp = "CHARGEUR|TRANSPORTEUR", message = "Le type doit être CHARGEUR ou TRANSPORTEUR.")
        String typeEntreprise,

        @NotBlank(message = "La raison sociale est obligatoire.")
        @Size(max = 200, message = "200 caractères maximum.")
        String raisonSociale,

        @NotBlank(message = "Le numéro RC est obligatoire.")
        @Size(max = 50, message = "50 caractères maximum.")
        String numeroRC,

        @NotBlank(message = "Le téléphone est obligatoire.")
        @Pattern(regexp = "^[+0-9 ().-]{6,30}$", message = "Numéro de téléphone invalide.")
        String telephone,

        @Email(message = "E-mail de l'entreprise invalide.")
        @Size(max = 254, message = "254 caractères maximum.")
        String emailEntreprise,

        @Size(max = 300, message = "300 caractères maximum.")
        String adresse,

        @NotNull(message = "La ville est obligatoire.")
        Long villeId,

        @NotBlank(message = "Le nom complet est obligatoire.")
        @Size(max = 150, message = "150 caractères maximum.")
        String nomComplet,

        @NotBlank(message = "L'e-mail est obligatoire.")
        @Email(message = "E-mail invalide.")
        @Size(max = 254, message = "254 caractères maximum.")
        String email,

        @NotBlank(message = "Le mot de passe est obligatoire.")
        @Size(min = 8, max = 128, message = "Le mot de passe doit contenir entre 8 et 128 caractères.")
        String motDePasse
) {
}
