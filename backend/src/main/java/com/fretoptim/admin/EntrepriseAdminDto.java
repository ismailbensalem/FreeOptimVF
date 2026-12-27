package com.fretoptim.admin;

import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.document.DocumentDto;
import com.fretoptim.flotte.FlotteDtos;

import java.time.Instant;
import java.util.List;

/** Vue complète d'une entreprise pour l'administrateur. */
public record EntrepriseAdminDto(
        Long id,
        String raisonSociale,
        String numeroRC,
        String telephone,
        String email,
        String adresse,
        String ville,
        String type,
        String statut,
        String motifRefus,
        Instant dateCreation,
        Instant dateDecision,
        String validateur,
        List<UtilisateurResume> utilisateurs,
        List<DocumentDto> documents,
        /** Pièces ENTREPRISE obligatoires sans document validé (information, pas une règle bloquante). */
        List<String> piecesObligatoiresManquantes,
        List<FlotteDtos.CamionDto> camions,
        List<FlotteDtos.ChauffeurDto> chauffeurs
) {

    public record UtilisateurResume(Long id, String email, String nomComplet, String role, boolean actif) {
    }

    /** Vue de liste (sans utilisateurs ni documents). */
    static EntrepriseAdminDto resume(Entreprise e) {
        return de(e, List.of(), List.of(), List.of(), List.of(), List.of());
    }

    static EntrepriseAdminDto de(Entreprise e, List<Utilisateur> utilisateurs, List<DocumentDto> documents,
                                 List<String> piecesManquantes, List<FlotteDtos.CamionDto> camions,
                                 List<FlotteDtos.ChauffeurDto> chauffeurs) {
        return new EntrepriseAdminDto(
                e.getId(), e.getRaisonSociale(), e.getNumeroRC(), e.getTelephone(), e.getEmail(), e.getAdresse(),
                e.getVille().getNom(), e.getType().name(), e.getStatut().name(), e.getMotifRefus(),
                e.getDateCreation(), e.getDateDecision(),
                e.getValidateur() == null ? null : e.getValidateur().getEmail(),
                utilisateurs.stream()
                        .map(u -> new UtilisateurResume(u.getId(), u.getEmail(), u.getNomComplet(), u.getRole().name(), u.isActif()))
                        .toList(),
                documents,
                piecesManquantes,
                camions,
                chauffeurs);
    }
}
