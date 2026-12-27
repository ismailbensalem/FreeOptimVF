package com.fretoptim.mission;

import com.fretoptim.flotte.FlotteDtos.Ref;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class MissionDtos {

    private MissionDtos() {
    }

    /** Ville avec coordonnées (pour la carte OpenStreetMap). */
    public record Lieu(Long id, String nom, BigDecimal latitude, BigDecimal longitude) {
    }

    public record EvaluationDto(Long id, Long missionId, String transporteur, String chargeur, int note,
                                String commentaire, Instant date) {
    }

    public record MissionDto(Long id, String statut, Long demandeId, String marchandise, String categorie,
                             BigDecimal poidsKg, Lieu villeDepart, Lieu villeArrivee, String adresseDepart,
                             String adresseArrivee, LocalDate dateDebut, LocalDate dateFin, Ref chargeur,
                             Ref transporteur, Ref camion, String typeCamion, Ref chauffeur, BigDecimal prix,
                             Instant dateCreation, EvaluationDto evaluation, long nombreIncidents,
                             /** Actions possibles pour l'utilisateur connecté (indication ; le serveur revérifie tout). */
                             List<String> actions) {
    }

    public record HistoriqueDto(StatutMission statutAvant, StatutMission statutApres, Instant dateHeure,
                                String commentaire, String auteur) {
    }

    public record IncidentDto(Long id, Long missionId, String auteur, String description, Instant dateHeureIncident,
                              Instant dateDeclaration) {
    }

    public record ChangementStatutRequest(
            @NotNull(message = "Le nouveau statut est obligatoire.") StatutMission statut,
            @Size(max = 1000, message = "1000 caractères maximum.") String commentaire) {
    }

    public record AffectationRequest(@NotNull(message = "Le chauffeur est obligatoire.") Long chauffeurId) {
    }

    public record IncidentRequest(
            @NotBlank(message = "La description est obligatoire.") @Size(max = 2000, message = "2000 caractères maximum.") String description,
            @NotNull(message = "La date et l'heure de l'incident sont obligatoires.") Instant dateHeureIncident) {
    }

    public record EvaluationRequest(
            @NotNull(message = "La note est obligatoire.") Integer note,
            @Size(max = 1000, message = "1000 caractères maximum.") String commentaire) {
    }
}
