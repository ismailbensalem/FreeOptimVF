package com.fretoptim.document;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Type de pièce justificative, paramétré par l'admin (décision D9). */
@Entity
@Table(name = "type_document")
public class TypeDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 150)
    private String libelle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CibleDocument cible;

    @Column(nullable = false)
    private boolean obligatoire;

    @Column(nullable = false)
    private boolean actif = true;

    protected TypeDocument() {
        // JPA
    }

    public TypeDocument(String code, String libelle, CibleDocument cible, boolean obligatoire) {
        this.code = code;
        this.libelle = libelle;
        this.cible = cible;
        this.obligatoire = obligatoire;
    }

    public void modifier(String libelle, boolean obligatoire, boolean actif) {
        this.libelle = libelle;
        this.obligatoire = obligatoire;
        this.actif = actif;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getLibelle() {
        return libelle;
    }

    public CibleDocument getCible() {
        return cible;
    }

    public boolean isObligatoire() {
        return obligatoire;
    }

    public boolean isActif() {
        return actif;
    }
}
