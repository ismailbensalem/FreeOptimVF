package com.fretoptim.referentiel;

import com.fretoptim.document.TypeDocumentDto;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/** DTO des référentiels : villes, types de camion, catégories de marchandises. */
public final class ReferentielDtos {

    private ReferentielDtos() {
    }

    // ------------------------------------------------------------------ villes

    public record VilleDto(Long id, String nom, BigDecimal latitude, BigDecimal longitude, boolean actif) {
        static VilleDto de(Ville v) {
            return new VilleDto(v.getId(), v.getNom(), v.getLatitude(), v.getLongitude(), v.isActif());
        }
    }

    /** Création ou modification d'une ville ; actif = null est compris comme true. */
    public record VilleRequest(
            @NotBlank(message = "Le nom est obligatoire.")
            @Size(max = 100, message = "100 caractères maximum.")
            String nom,

            @NotNull(message = "La latitude est obligatoire.")
            @DecimalMin(value = "-90", message = "Latitude entre -90 et 90.")
            @DecimalMax(value = "90", message = "Latitude entre -90 et 90.")
            @Digits(integer = 3, fraction = 6, message = "6 décimales au maximum.")
            BigDecimal latitude,

            @NotNull(message = "La longitude est obligatoire.")
            @DecimalMin(value = "-180", message = "Longitude entre -180 et 180.")
            @DecimalMax(value = "180", message = "Longitude entre -180 et 180.")
            @Digits(integer = 3, fraction = 6, message = "6 décimales au maximum.")
            BigDecimal longitude,

            Boolean actif
    ) {
    }

    // ------------------------------------------------------------------ types de camion

    public record TypeCamionDto(Long id, String code, String libelle, boolean actif) {
        static TypeCamionDto de(TypeCamion t) {
            return new TypeCamionDto(t.getId(), t.getCode(), t.getLibelle(), t.isActif());
        }
    }

    public record TypeCamionCreation(
            @NotBlank(message = "Le code est obligatoire.")
            @Pattern(regexp = "[A-Z0-9_]{2,50}", message = "Code : 2 à 50 caractères, majuscules, chiffres ou _.")
            String code,

            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 150, message = "150 caractères maximum.")
            String libelle
    ) {
    }

    /** Le code ne change pas (des camions et des catégories peuvent y être rattachés). */
    public record TypeCamionModification(
            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 150, message = "150 caractères maximum.")
            String libelle,

            boolean actif
    ) {
    }

    // ------------------------------------------------------------------ catégories

    public record CategorieDto(Long id, String libelle, String contraintes, boolean actif,
                               List<TypeCamionDto> typesCamion, List<TypeDocumentDto> piecesExigees) {

        /** seulementActifs = true pour la vue publique (types désactivés masqués). */
        static CategorieDto de(CategorieMarchandise c, boolean seulementActifs) {
            return new CategorieDto(c.getId(), c.getLibelle(), c.getContraintes(), c.isActif(),
                    c.getTypesCamion().stream()
                            .filter(t -> !seulementActifs || t.isActif())
                            .map(TypeCamionDto::de)
                            .sorted(Comparator.comparing(TypeCamionDto::libelle))
                            .toList(),
                    c.getPiecesExigees().stream()
                            .filter(t -> !seulementActifs || t.isActif())
                            .map(TypeDocumentDto::de)
                            .sorted(Comparator.comparing(TypeDocumentDto::libelle))
                            .toList());
        }
    }

    /** Création ou modification d'une catégorie ; actif = null est compris comme true. */
    public record CategorieRequest(
            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 150, message = "150 caractères maximum.")
            String libelle,

            @Size(max = 1000, message = "1000 caractères maximum.")
            String contraintes,

            @NotEmpty(message = "Choisir au moins un type de camion compatible.")
            List<@NotNull Long> typesCamionIds,

            List<@NotNull Long> piecesExigeesIds,

            Boolean actif
    ) {
    }
}
