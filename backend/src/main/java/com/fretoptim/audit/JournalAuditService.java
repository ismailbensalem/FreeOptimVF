package com.fretoptim.audit;

import com.fretoptim.common.PageDto;
import com.fretoptim.compte.Utilisateur;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;

@Stateless
public class JournalAuditService {

    @PersistenceContext
    EntityManager em;

    /**
     * Enregistre une opération sensible dans la MÊME transaction que l'opération elle-même :
     * si l'opération est annulée, la trace l'est aussi (et inversement).
     */
    @TransactionAttribute(TransactionAttributeType.MANDATORY)
    public void enregistrer(Utilisateur auteur, String action, String typeObjet, Long objetId, String details) {
        em.persist(new JournalAudit(auteur, action, typeObjet, objetId, details));
    }

    public PageDto<AuditDto> lister(int page, int size) {
        int p = PageDto.page(page);
        int s = PageDto.size(size);
        List<AuditDto> items = em.createQuery(
                        "SELECT a FROM JournalAudit a LEFT JOIN FETCH a.utilisateur ORDER BY a.dateHeure DESC, a.id DESC",
                        JournalAudit.class)
                .setFirstResult(p * s)
                .setMaxResults(s)
                .getResultStream()
                .map(AuditDto::de)
                .toList();
        long total = em.createQuery("SELECT COUNT(a) FROM JournalAudit a", Long.class).getSingleResult();
        return new PageDto<>(items, total, p, s);
    }
}
