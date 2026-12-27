package com.fretoptim.offre;

import com.fretoptim.flotte.FlotteDtos.Ref;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class OffreDtos {

    private OffreDtos() {
    }

    /** Offre telle que vue par le chargeur (comparaison), le transporteur (ses offres) et l'admin. */
    public record OffreDto(Long id, Long demandeId, String demandeResume, String statutDemande, Ref transporteur,
                           Double noteMoyenneTransporteur, long nombreEvaluations,
                           Long camionId, String immatriculation, String typeCamion, BigDecimal capaciteKg,
                           BigDecimal prix, String commentaire, String statut, Instant dateProposition,
                           Instant dateDecision, Long missionId) {
    }

    public record OffreRequest(
            @NotNull(message = "Le camion proposé est obligatoire.")
            Long camionId,

            @NotNull(message = "Le prix est obligatoire.")
            @DecimalMin(value = "0", inclusive = false, message = "Le prix doit être positif.")
            @Digits(integer = 10, fraction = 2, message = "Prix invalide (2 décimales au maximum).")
            BigDecimal prix,

            @Size(max = 1000, message = "1000 caractères maximum.")
            String commentaire
    ) {
    }

    /** Réponse à l'acceptation : la mission créée. */
    public record MissionCreee(Long missionId, String statut, Long offreId, Long demandeId, String immatriculation,
                               LocalDate dateDebut, LocalDate dateFin) {
    }
}
