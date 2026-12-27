package com.fretoptim.demande;

import com.fretoptim.common.ApiException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Règles métier des demandes de transport. Classe pure, testée unitairement (ReglesDemandeTest). */
public final class ReglesDemande {

    private ReglesDemande() {
    }

    /** Date de chargement non passée ; livraison souhaitée le même jour ou après (H13). */
    public static void verifierDates(LocalDate chargement, LocalDate livraison, LocalDate aujourdhui) {
        if (chargement.isBefore(aujourdhui)) {
            throw ApiException.badRequest("DATE_CHARGEMENT_PASSEE", "La date de chargement est déjà passée.");
        }
        if (livraison.isBefore(chargement)) {
            throw ApiException.badRequest("DATES_INCOHERENTES",
                    "La date de livraison souhaitée doit être égale ou postérieure à la date de chargement.");
        }
    }

    /**
     * D6 : sans offre acceptée, la demande expire à la fin du jour de chargement, fuseau Africa/Casablanca.
     * L'instant renvoyé est minuit (début du jour suivant) : la demande est expirée à partir de cet instant.
     */
    public static Instant dateExpiration(LocalDate chargement, ZoneId zone) {
        return chargement.plusDays(1).atStartOfDay(zone).toInstant();
    }

    public static boolean estEchue(Instant dateExpiration, Instant maintenant) {
        return !maintenant.isBefore(dateExpiration);
    }

    /** H16 : modification possible seulement tant que la demande est PUBLIEE (et sans offre, contrôlé au lot des offres). */
    public static void verifierModifiable(StatutDemande statut) {
        if (statut != StatutDemande.PUBLIEE) {
            throw ApiException.conflict("TRANSITION_INTERDITE",
                    "Seule une demande publiée peut être modifiée (statut actuel : " + statut + ").");
        }
    }

    /**
     * D7 : annulation par le chargeur avant le statut CHARGÉE. À ce stade, seule une demande PUBLIEE peut être
     * annulée ; l'annulation d'une demande ATTRIBUEE (mission encore ATTRIBUEE, H2) arrive avec les missions.
     */
    public static void verifierAnnulable(StatutDemande statut) {
        if (statut != StatutDemande.PUBLIEE) {
            throw ApiException.conflict("TRANSITION_INTERDITE",
                    "Cette demande ne peut plus être annulée (statut actuel : " + statut + ").");
        }
    }
}
