package com.fretoptim.referentiel;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.ApiException;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.document.CibleDocument;
import com.fretoptim.document.TypeDocument;
import com.fretoptim.referentiel.ReferentielDtos.CategorieDto;
import com.fretoptim.referentiel.ReferentielDtos.CategorieRequest;
import com.fretoptim.referentiel.ReferentielDtos.TypeCamionCreation;
import com.fretoptim.referentiel.ReferentielDtos.TypeCamionDto;
import com.fretoptim.referentiel.ReferentielDtos.TypeCamionModification;
import com.fretoptim.referentiel.ReferentielDtos.VilleDto;
import com.fretoptim.referentiel.ReferentielDtos.VilleRequest;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Référentiels gérés par l'administrateur (CONCEPTION.md, lot « référentiels »).
 * Un élément n'est jamais supprimé : il est désactivé (il peut déjà être utilisé par des entreprises,
 * des camions ou des demandes). Toute modification est tracée dans le journal d'audit.
 */
@Stateless
public class ReferentielService {

    @PersistenceContext
    EntityManager em;

    @Inject
    JournalAuditService audit;

    // ================================================================== villes

    public List<VilleDto> villes(boolean seulementActives) {
        String filtre = seulementActives ? " WHERE v.actif = true" : "";
        return em.createQuery("SELECT v FROM Ville v" + filtre + " ORDER BY v.nom", Ville.class)
                .getResultStream().map(VilleDto::de).toList();
    }

    public VilleDto creerVille(VilleRequest r, long adminId) {
        String nom = r.nom().trim();
        verifierNomVilleLibre(nom, null);
        Ville v = new Ville(nom, r.latitude(), r.longitude());
        if (Boolean.FALSE.equals(r.actif())) {
            v.modifier(nom, r.latitude(), r.longitude(), false);
        }
        em.persist(v);
        em.flush();
        tracer(adminId, "CREATION_VILLE", "VILLE", v.getId(), nom + " (" + v.getLatitude() + ", " + v.getLongitude() + ")");
        return VilleDto.de(v);
    }

    public VilleDto modifierVille(long id, VilleRequest r, long adminId) {
        Ville v = trouver(Ville.class, id, "Ville introuvable.");
        String nom = r.nom().trim();
        verifierNomVilleLibre(nom, id);
        v.modifier(nom, r.latitude(), r.longitude(), !Boolean.FALSE.equals(r.actif()));
        tracer(adminId, "MODIFICATION_VILLE", "VILLE", id,
                nom + " (" + v.getLatitude() + ", " + v.getLongitude() + ")" + (v.isActif() ? "" : ", désactivée"));
        return VilleDto.de(v);
    }

    private void verifierNomVilleLibre(String nom, Long saufId) {
        var q = em.createQuery("SELECT COUNT(v) FROM Ville v WHERE lower(v.nom) = :nom"
                + (saufId == null ? "" : " AND v.id <> :id"), Long.class)
                .setParameter("nom", nom.toLowerCase(Locale.ROOT));
        if (saufId != null) {
            q.setParameter("id", saufId);
        }
        long n = q.getSingleResult();
        if (n > 0) {
            throw ApiException.conflict("NOM_DEJA_UTILISE", "Une ville porte déjà ce nom.");
        }
    }

    // ================================================================== types de camion

    public List<TypeCamionDto> typesCamion(boolean seulementActifs) {
        String filtre = seulementActifs ? " WHERE t.actif = true" : "";
        return em.createQuery("SELECT t FROM TypeCamion t" + filtre + " ORDER BY t.libelle", TypeCamion.class)
                .getResultStream().map(TypeCamionDto::de).toList();
    }

    public TypeCamionDto creerTypeCamion(TypeCamionCreation r, long adminId) {
        long n = em.createQuery("SELECT COUNT(t) FROM TypeCamion t WHERE t.code = :code", Long.class)
                .setParameter("code", r.code()).getSingleResult();
        if (n > 0) {
            throw ApiException.conflict("CODE_DEJA_UTILISE", "Un type de camion existe déjà avec ce code.");
        }
        TypeCamion t = new TypeCamion(r.code(), r.libelle().trim());
        em.persist(t);
        em.flush();
        tracer(adminId, "CREATION_TYPE_CAMION", "TYPE_CAMION", t.getId(), t.getCode() + " — " + t.getLibelle());
        return TypeCamionDto.de(t);
    }

    public TypeCamionDto modifierTypeCamion(long id, TypeCamionModification r, long adminId) {
        TypeCamion t = trouver(TypeCamion.class, id, "Type de camion introuvable.");
        t.modifier(r.libelle().trim(), r.actif());
        tracer(adminId, "MODIFICATION_TYPE_CAMION", "TYPE_CAMION", id,
                t.getCode() + " — " + t.getLibelle() + (t.isActif() ? "" : ", désactivé"));
        return TypeCamionDto.de(t);
    }

    // ================================================================== catégories

    /** seulementActives = vue publique : catégories actives, types et pièces désactivés masqués. */
    public List<CategorieDto> categories(boolean seulementActives) {
        String filtre = seulementActives ? " WHERE c.actif = true" : "";
        return em.createQuery("SELECT DISTINCT c FROM CategorieMarchandise c LEFT JOIN FETCH c.typesCamion"
                        + filtre + " ORDER BY c.libelle", CategorieMarchandise.class)
                .getResultStream().map(c -> CategorieDto.de(c, seulementActives)).toList();
    }

    public CategorieDto creerCategorie(CategorieRequest r, long adminId) {
        String libelle = r.libelle().trim();
        verifierLibelleCategorieLibre(libelle, null);
        CategorieMarchandise c = new CategorieMarchandise(libelle);
        appliquer(c, r, libelle);
        em.persist(c);
        em.flush();
        tracer(adminId, "CREATION_CATEGORIE", "CATEGORIE_MARCHANDISE", c.getId(), resume(c));
        return CategorieDto.de(c, false);
    }

    public CategorieDto modifierCategorie(long id, CategorieRequest r, long adminId) {
        CategorieMarchandise c = trouver(CategorieMarchandise.class, id, "Catégorie introuvable.");
        String libelle = r.libelle().trim();
        verifierLibelleCategorieLibre(libelle, id);
        appliquer(c, r, libelle);
        tracer(adminId, "MODIFICATION_CATEGORIE", "CATEGORIE_MARCHANDISE", id, resume(c));
        return CategorieDto.de(c, false);
    }

    private void appliquer(CategorieMarchandise c, CategorieRequest r, String libelle) {
        Set<TypeCamion> types = new LinkedHashSet<>();
        for (Long idType : r.typesCamionIds()) {
            TypeCamion t = em.find(TypeCamion.class, idType);
            if (t == null || !t.isActif()) {
                throw ApiException.badRequest("TYPE_CAMION_INCONNU", "Type de camion inconnu ou désactivé (id " + idType + ").");
            }
            types.add(t);
        }
        Set<TypeDocument> pieces = new LinkedHashSet<>();
        for (Long idPiece : r.piecesExigeesIds() == null ? List.<Long>of() : r.piecesExigeesIds()) {
            TypeDocument d = em.find(TypeDocument.class, idPiece);
            if (d == null || !d.isActif()) {
                throw ApiException.badRequest("TYPE_DOCUMENT_INCONNU", "Type de pièce inconnu ou désactivé (id " + idPiece + ").");
            }
            if (d.getCible() != CibleDocument.MARCHANDISE) {
                throw ApiException.badRequest("CIBLE_INCORRECTE",
                        "« " + d.getLibelle() + " » n'est pas une pièce de marchandise (cible " + d.getCible() + ").");
            }
            pieces.add(d);
        }
        String contraintes = r.contraintes() == null || r.contraintes().isBlank() ? null : r.contraintes().trim();
        c.modifier(libelle, contraintes, !Boolean.FALSE.equals(r.actif()), types, pieces);
    }

    private void verifierLibelleCategorieLibre(String libelle, Long saufId) {
        var q = em.createQuery("SELECT COUNT(c) FROM CategorieMarchandise c WHERE lower(c.libelle) = :l"
                + (saufId == null ? "" : " AND c.id <> :id"), Long.class)
                .setParameter("l", libelle.toLowerCase(Locale.ROOT));
        if (saufId != null) {
            q.setParameter("id", saufId);
        }
        long n = q.getSingleResult();
        if (n > 0) {
            throw ApiException.conflict("LIBELLE_DEJA_UTILISE", "Une catégorie porte déjà ce libellé.");
        }
    }

    private static String resume(CategorieMarchandise c) {
        return c.getLibelle() + " — camions : "
                + String.join(", ", c.getTypesCamion().stream().map(TypeCamion::getCode).sorted().toList())
                + (c.getPiecesExigees().isEmpty() ? "" : " — pièces : "
                + String.join(", ", c.getPiecesExigees().stream().map(TypeDocument::getCode).sorted().toList()))
                + (c.isActif() ? "" : ", désactivée");
    }

    // ================================================================== commun

    private <T> T trouver(Class<T> classe, long id, String message) {
        T e = em.find(classe, id);
        if (e == null) {
            throw ApiException.notFound(message);
        }
        return e;
    }

    private void tracer(long adminId, String action, String typeObjet, Long objetId, String details) {
        audit.enregistrer(em.find(Utilisateur.class, adminId), action, typeObjet, objetId, details);
    }
}
