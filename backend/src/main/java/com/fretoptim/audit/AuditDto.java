package com.fretoptim.audit;

import java.time.Instant;

public record AuditDto(Long id, Instant dateHeure, String auteur, String action, String typeObjet,
                       Long objetId, String details) {

    static AuditDto de(JournalAudit a) {
        String auteur = a.getUtilisateur() == null ? "Système" : a.getUtilisateur().getEmail();
        return new AuditDto(a.getId(), a.getDateHeure(), auteur, a.getAction(), a.getTypeObjet(),
                a.getObjetId(), a.getDetails());
    }
}
