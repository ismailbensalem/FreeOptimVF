package com.fretoptim.demande;

import com.fretoptim.flotte.FlotteDtos.Ref;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class DemandeDtos {

    private DemandeDtos() {
    }

    public record DemandeDto(
            Long id,
            Ref entreprise,
            Ref categorie,
            String descriptionMarchandise,
            BigDecimal poidsKg,
            BigDecimal volumeM3,
            Ref villeDepart,
            String adresseDepart,
            Ref villeArrivee,
            String adresseArrivee,
            LocalDate dateChargement,
            LocalDate dateLivraisonSouhaitee,
            Ref typeCamionRequis,
            String contraintes,
            String statut,
            Instant datePublication,
            Instant dateExpiration,
            Instant dateAnnulation,
            /** Actions possibles pour le chargeur propriétaire (indication pour l'interface ; le serveur revérifie). */
            boolean modifiable,
            boolean annulable,
            long nombreOffres,
            Long missionId,
            String statutMission
    ) {
        /** Vue sans informations d'offres ni de mission (utilisée par le matching). */
        public static DemandeDto de(DemandeTransport d) {
            return de(d, 0, null, null);
        }

        /** H16 : modifiable si PUBLIEE et sans offre ; D7/H2 : annulable si PUBLIEE ou mission encore ATTRIBUEE. */
        public static DemandeDto de(DemandeTransport d, long nombreOffres, Long missionId, String statutMission) {
            boolean publiee = d.getStatut() == StatutDemande.PUBLIEE;
            boolean annulable = publiee || (d.getStatut() == StatutDemande.ATTRIBUEE && "ATTRIBUEE".equals(statutMission));
            return new DemandeDto(d.getId(),
                    new Ref(d.getEntreprise().getId(), d.getEntreprise().getRaisonSociale()),
                    new Ref(d.getCategorie().getId(), d.getCategorie().getLibelle()),
                    d.getDescriptionMarchandise(), d.getPoidsKg(), d.getVolumeM3(),
                    new Ref(d.getVilleDepart().getId(), d.getVilleDepart().getNom()), d.getAdresseDepart(),
                    new Ref(d.getVilleArrivee().getId(), d.getVilleArrivee().getNom()), d.getAdresseArrivee(),
                    d.getDateChargement(), d.getDateLivraisonSouhaitee(),
                    d.getTypeCamionRequis() == null ? null
                            : new Ref(d.getTypeCamionRequis().getId(), d.getTypeCamionRequis().getLibelle()),
                    d.getContraintes(), d.getStatut().name(), d.getDatePublication(), d.getDateExpiration(),
                    d.getDateAnnulation(), publiee && nombreOffres == 0, annulable, nombreOffres, missionId, statutMission);
        }
    }

    public record DemandeRequest(
            @NotNull(message = "La catégorie de marchandise est obligatoire.")
            Long categorieId,

            @NotBlank(message = "La description de la marchandise est obligatoire.")
            @Size(max = 300, message = "300 caractères maximum.")
            String descriptionMarchandise,

            @NotNull(message = "Le poids est obligatoire.")
            @DecimalMin(value = "0", inclusive = false, message = "Le poids doit être positif.")
            @Digits(integer = 8, fraction = 2, message = "Poids invalide (2 décimales au maximum).")
            BigDecimal poidsKg,

            /** Facultatif (« volume si nécessaire », cahier 3.2). */
            @DecimalMin(value = "0", inclusive = false, message = "Le volume doit être positif.")
            @Digits(integer = 8, fraction = 2, message = "Volume invalide (2 décimales au maximum).")
            BigDecimal volumeM3,

            @NotNull(message = "La ville de départ est obligatoire.")
            Long villeDepartId,

            @Size(max = 300, message = "300 caractères maximum.")
            String adresseDepart,

            @NotNull(message = "La ville d'arrivée est obligatoire.")
            Long villeArriveeId,

            @Size(max = 300, message = "300 caractères maximum.")
            String adresseArrivee,

            @NotNull(message = "La date de chargement est obligatoire.")
            LocalDate dateChargement,

            @NotNull(message = "La date de livraison souhaitée est obligatoire.")
            LocalDate dateLivraisonSouhaitee,

            /** Facultatif : doit faire partie des types compatibles avec la catégorie. */
            Long typeCamionRequisId,

            @Size(max = 1000, message = "1000 caractères maximum.")
            String contraintes
    ) {
    }
}
