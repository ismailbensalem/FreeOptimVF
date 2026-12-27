package com.fretoptim.referentiel;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "type_camion")
public class TypeCamion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50, updatable = false)
    private String code;

    @Column(nullable = false, length = 150)
    private String libelle;

    @Column(nullable = false)
    private boolean actif = true;

    protected TypeCamion() {
        // JPA
    }

    public TypeCamion(String code, String libelle) {
        this.code = code;
        this.libelle = libelle;
    }

    public void modifier(String libelle, boolean actif) {
        this.libelle = libelle;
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

    public boolean isActif() {
        return actif;
    }
}
