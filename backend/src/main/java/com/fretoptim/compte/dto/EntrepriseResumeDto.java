package com.fretoptim.compte.dto;

import com.fretoptim.compte.Entreprise;

/** Informations d'entreprise visibles par ses propres utilisateurs. */
public record EntrepriseResumeDto(Long id, String raisonSociale, String type, String statut,
                                  String motifRefus, String ville) {

    public static EntrepriseResumeDto de(Entreprise e) {
        return new EntrepriseResumeDto(e.getId(), e.getRaisonSociale(), e.getType().name(), e.getStatut().name(),
                e.getMotifRefus(), e.getVille().getNom());
    }
}
