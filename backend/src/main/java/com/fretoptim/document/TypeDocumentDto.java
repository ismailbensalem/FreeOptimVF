package com.fretoptim.document;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TypeDocumentDto(Long id, String code, String libelle, String cible, boolean obligatoire, boolean actif) {

    public static TypeDocumentDto de(TypeDocument t) {
        return new TypeDocumentDto(t.getId(), t.getCode(), t.getLibelle(), t.getCible().name(), t.isObligatoire(), t.isActif());
    }

    /** Création d'un type de pièce par l'admin. */
    public record Creation(
            @NotBlank(message = "Le code est obligatoire.")
            @Pattern(regexp = "[A-Z0-9_]{2,50}", message = "Code : 2 à 50 caractères, majuscules, chiffres ou _.")
            String code,

            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 150, message = "150 caractères maximum.")
            String libelle,

            @NotNull(message = "La cible est obligatoire.")
            @Pattern(regexp = "ENTREPRISE|CHAUFFEUR|CAMION|MARCHANDISE", message = "Cible : ENTREPRISE, CHAUFFEUR, CAMION ou MARCHANDISE.")
            String cible,

            boolean obligatoire
    ) {
    }

    /** Modification (le code et la cible ne changent pas : des documents peuvent déjà y être rattachés). */
    public record Modification(
            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 150, message = "150 caractères maximum.")
            String libelle,

            boolean obligatoire,

            boolean actif
    ) {
    }
}
