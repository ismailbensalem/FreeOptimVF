package com.fretoptim.referentiel;

import com.fretoptim.document.TypeDocument;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Catégorie de marchandise (cahier, section 4) : contraintes de transport, types de camion
 * admissibles (RM2) et pièces exigées (types de document de cible MARCHANDISE).
 */
@Entity
@Table(name = "categorie_marchandise")
public class CategorieMarchandise {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String libelle;

    @Column(length = 1000)
    private String contraintes;

    @Column(nullable = false)
    private boolean actif = true;

    @ManyToMany
    @JoinTable(name = "categorie_type_camion",
            joinColumns = @JoinColumn(name = "categorie_id"),
            inverseJoinColumns = @JoinColumn(name = "type_camion_id"))
    private Set<TypeCamion> typesCamion = new LinkedHashSet<>();

    @ManyToMany
    @JoinTable(name = "categorie_type_document",
            joinColumns = @JoinColumn(name = "categorie_id"),
            inverseJoinColumns = @JoinColumn(name = "type_document_id"))
    private Set<TypeDocument> piecesExigees = new LinkedHashSet<>();

    protected CategorieMarchandise() {
        // JPA
    }

    public CategorieMarchandise(String libelle) {
        this.libelle = libelle;
    }

    public void modifier(String libelle, String contraintes, boolean actif,
                         Set<TypeCamion> typesCamion, Set<TypeDocument> piecesExigees) {
        this.libelle = libelle;
        this.contraintes = contraintes;
        this.actif = actif;
        this.typesCamion.clear();
        this.typesCamion.addAll(typesCamion);
        this.piecesExigees.clear();
        this.piecesExigees.addAll(piecesExigees);
    }

    public Long getId() {
        return id;
    }

    public String getLibelle() {
        return libelle;
    }

    public String getContraintes() {
        return contraintes;
    }

    public boolean isActif() {
        return actif;
    }

    public Set<TypeCamion> getTypesCamion() {
        return typesCamion;
    }

    public Set<TypeDocument> getPiecesExigees() {
        return piecesExigees;
    }
}
