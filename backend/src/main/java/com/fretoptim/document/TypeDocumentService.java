package com.fretoptim.document;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.ApiException;
import com.fretoptim.compte.Utilisateur;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

import java.util.List;

/** Référentiel paramétrable des pièces justificatives (D9). */
@Stateless
public class TypeDocumentService {

    @PersistenceContext
    EntityManager em;

    @Inject
    JournalAuditService audit;

    /** Types actifs, éventuellement filtrés par cible (visibles par les utilisateurs connectés). */
    public List<TypeDocumentDto> listerActifs(CibleDocument cible) {
        String filtre = cible == null ? "" : " AND t.cible = :cible";
        TypedQuery<TypeDocument> q = em.createQuery(
                "SELECT t FROM TypeDocument t WHERE t.actif = true" + filtre + " ORDER BY t.cible, t.libelle", TypeDocument.class);
        if (cible != null) {
            q.setParameter("cible", cible);
        }
        return q.getResultStream().map(TypeDocumentDto::de).toList();
    }

    /** Tous les types, actifs ou non (admin). */
    public List<TypeDocumentDto> listerTous() {
        return em.createQuery("SELECT t FROM TypeDocument t ORDER BY t.cible, t.libelle", TypeDocument.class)
                .getResultStream().map(TypeDocumentDto::de).toList();
    }

    public TypeDocumentDto creer(TypeDocumentDto.Creation r, long adminId) {
        long existe = em.createQuery("SELECT COUNT(t) FROM TypeDocument t WHERE t.code = :code", Long.class)
                .setParameter("code", r.code()).getSingleResult();
        if (existe > 0) {
            throw ApiException.conflict("CODE_DEJA_UTILISE", "Un type de pièce existe déjà avec ce code.");
        }
        TypeDocument t = new TypeDocument(r.code(), r.libelle().trim(), CibleDocument.valueOf(r.cible()), r.obligatoire());
        em.persist(t);
        em.flush();
        audit.enregistrer(em.find(Utilisateur.class, adminId), "CREATION_TYPE_DOCUMENT", "TYPE_DOCUMENT", t.getId(),
                t.getCode() + " — " + t.getLibelle() + " (" + t.getCible() + (t.isObligatoire() ? ", obligatoire" : "") + ")");
        return TypeDocumentDto.de(t);
    }

    public TypeDocumentDto modifier(long id, TypeDocumentDto.Modification r, long adminId) {
        TypeDocument t = em.find(TypeDocument.class, id);
        if (t == null) {
            throw ApiException.notFound("Type de pièce introuvable.");
        }
        t.modifier(r.libelle().trim(), r.obligatoire(), r.actif());
        audit.enregistrer(em.find(Utilisateur.class, adminId), "MODIFICATION_TYPE_DOCUMENT", "TYPE_DOCUMENT", t.getId(),
                t.getCode() + " — " + t.getLibelle() + (t.isObligatoire() ? ", obligatoire" : ", facultatif")
                        + (t.isActif() ? ", actif" : ", désactivé"));
        return TypeDocumentDto.de(t);
    }
}
