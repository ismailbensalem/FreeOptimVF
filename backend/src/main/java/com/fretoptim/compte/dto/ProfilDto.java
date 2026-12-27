package com.fretoptim.compte.dto;

import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.Utilisateur;

/** Profil de l'utilisateur connecté (GET /api/auth/me). entreprise = null pour un ADMIN. */
public record ProfilDto(Long id, String email, String nomComplet, String role, EntrepriseResumeDto entreprise) {

    public static ProfilDto de(Utilisateur u) {
        Entreprise e = u.getEntreprise();
        return new ProfilDto(u.getId(), u.getEmail(), u.getNomComplet(), u.getRole().name(),
                e == null ? null : EntrepriseResumeDto.de(e));
    }
}
