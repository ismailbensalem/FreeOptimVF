package com.fretoptim.flotte;

import com.fretoptim.config.AppConfig;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** DTO de la flotte : camions, chauffeurs, disponibilités. */
public final class FlotteDtos {

    private FlotteDtos() {
    }

    /** Référence courte vers un élément de référentiel (type de camion, ville). */
    public record Ref(Long id, String libelle) {
    }

    // ------------------------------------------------------------------ camions

    public record CamionDto(Long id, String immatriculation, Ref typeCamion, String typeCamionCode,
                            BigDecimal capaciteKg, BigDecimal volumeM3, Ref villeActuelle, String etat,
                            /** Pièces CAMION obligatoires sans document validé. */
                            List<String> piecesObligatoiresManquantes) {

        static CamionDto de(Camion c, List<String> manquantes) {
            return new CamionDto(c.getId(), c.getImmatriculation(),
                    new Ref(c.getType().getId(), c.getType().getLibelle()), c.getType().getCode(),
                    c.getCapaciteKg(), c.getVolumeM3(),
                    new Ref(c.getVilleActuelle().getId(), c.getVilleActuelle().getNom()),
                    c.getEtat().name(), manquantes);
        }
    }

    public record CamionRequest(
            @NotBlank(message = "L'immatriculation est obligatoire.")
            @Pattern(regexp = "^[\\p{L}0-9 -]{3,20}$", message = "Immatriculation : 3 à 20 caractères (lettres, chiffres, espaces, tirets).")
            String immatriculation,

            @NotNull(message = "Le type de camion est obligatoire.")
            Long typeCamionId,

            @NotNull(message = "La capacité est obligatoire.")
            @DecimalMin(value = "0", inclusive = false, message = "La capacité doit être positive.")
            @Digits(integer = 8, fraction = 2, message = "Capacité invalide (2 décimales au maximum).")
            BigDecimal capaciteKg,

            @NotNull(message = "Le volume est obligatoire.")
            @DecimalMin(value = "0", inclusive = false, message = "Le volume doit être positif.")
            @Digits(integer = 8, fraction = 2, message = "Volume invalide (2 décimales au maximum).")
            BigDecimal volumeM3,

            @NotNull(message = "La ville actuelle est obligatoire.")
            Long villeActuelleId,

            /** ACTIF (par défaut) ou INDISPONIBLE. */
            @Pattern(regexp = "ACTIF|INDISPONIBLE", message = "État : ACTIF ou INDISPONIBLE.")
            String etat
    ) {
    }

    // ------------------------------------------------------------------ chauffeurs

    public record ChauffeurDto(Long id, String nom, String prenom, String numeroIdentite, String numeroPermis,
                               String categoriePermis, LocalDate expirationPermis, boolean permisExpire,
                               String statut, String motif, String validateur,
                               List<String> piecesObligatoiresManquantes) {

        public static ChauffeurDto de(Chauffeur c, List<String> manquantes) {
            return new ChauffeurDto(c.getId(), c.getNom(), c.getPrenom(), c.getNumeroIdentite(), c.getNumeroPermis(),
                    c.getCategoriePermis(), c.getExpirationPermis(),
                    c.getExpirationPermis().isBefore(AppConfig.aujourdhui()),
                    c.getStatut().name(), c.getMotif(),
                    c.getValidateur() == null ? null : c.getValidateur().getEmail(), manquantes);
        }
    }

    public record ChauffeurRequest(
            @NotBlank(message = "Le nom est obligatoire.")
            @Size(max = 100, message = "100 caractères maximum.")
            String nom,

            @NotBlank(message = "Le prénom est obligatoire.")
            @Size(max = 100, message = "100 caractères maximum.")
            String prenom,

            @NotBlank(message = "Le numéro d'identité est obligatoire.")
            @Pattern(regexp = "^[\\p{L}0-9 -]{3,30}$", message = "Numéro d'identité : 3 à 30 caractères.")
            String numeroIdentite,

            @NotBlank(message = "Le numéro de permis est obligatoire.")
            @Pattern(regexp = "^[\\p{L}0-9 /-]{3,30}$", message = "Numéro de permis : 3 à 30 caractères.")
            String numeroPermis,

            @NotBlank(message = "La catégorie de permis est obligatoire.")
            @Pattern(regexp = "^[\\p{L}0-9+ ]{1,10}$", message = "Catégorie : 1 à 10 caractères (ex. C, CE).")
            String categoriePermis,

            @NotNull(message = "La date d'expiration du permis est obligatoire.")
            LocalDate expirationPermis
    ) {
    }

    // ------------------------------------------------------------------ disponibilités

    public record DisponibiliteDto(Long id, Long camionId, String immatriculation, Ref villeDepart,
                                   Ref villeDestination, LocalDate dateDebut, LocalDate dateFin,
                                   BigDecimal capaciteDisponibleKg, boolean expiree) {

        static DisponibiliteDto de(Disponibilite d) {
            return new DisponibiliteDto(d.getId(), d.getCamion().getId(), d.getCamion().getImmatriculation(),
                    new Ref(d.getVilleDepart().getId(), d.getVilleDepart().getNom()),
                    d.getVilleDestination() == null ? null
                            : new Ref(d.getVilleDestination().getId(), d.getVilleDestination().getNom()),
                    d.getDateDebut(), d.getDateFin(), d.getCapaciteDisponibleKg(),
                    ReglesFlotte.expiree(d.getDateFin(), AppConfig.aujourdhui()));
        }
    }

    public record DisponibiliteRequest(
            @NotNull(message = "Le camion est obligatoire.")
            Long camionId,

            @NotNull(message = "La ville de départ est obligatoire.")
            Long villeDepartId,

            /** Facultative (décision D5). */
            Long villeDestinationId,

            @NotNull(message = "La date de début est obligatoire.")
            LocalDate dateDebut,

            @NotNull(message = "La date de fin est obligatoire.")
            LocalDate dateFin,

            @NotNull(message = "La capacité disponible est obligatoire.")
            @DecimalMin(value = "0", inclusive = false, message = "La capacité doit être positive.")
            @Digits(integer = 8, fraction = 2, message = "Capacité invalide (2 décimales au maximum).")
            BigDecimal capaciteDisponibleKg
    ) {
    }
}
