package com.fretoptim.audit;

import com.fretoptim.compte.Utilisateur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** Trace d'une opération sensible. Jamais modifiée ni supprimée par l'application. */
@Entity
@Table(name = "journal_audit")
public class JournalAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "date_heure", nullable = false, updatable = false)
    private Instant dateHeure = Instant.now();

    /** null = action du système. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id", updatable = false)
    private Utilisateur utilisateur;

    @Column(nullable = false, length = 60, updatable = false)
    private String action;

    @Column(name = "type_objet", nullable = false, length = 60, updatable = false)
    private String typeObjet;

    @Column(name = "objet_id", updatable = false)
    private Long objetId;

    @Column(length = 2000, updatable = false)
    private String details;

    protected JournalAudit() {
        // JPA
    }

    public JournalAudit(Utilisateur utilisateur, String action, String typeObjet, Long objetId, String details) {
        this.utilisateur = utilisateur;
        this.action = action;
        this.typeObjet = typeObjet;
        this.objetId = objetId;
        this.details = details;
    }

    public Long getId() {
        return id;
    }

    public Instant getDateHeure() {
        return dateHeure;
    }

    public Utilisateur getUtilisateur() {
        return utilisateur;
    }

    public String getAction() {
        return action;
    }

    public String getTypeObjet() {
        return typeObjet;
    }

    public Long getObjetId() {
        return objetId;
    }

    public String getDetails() {
        return details;
    }
}
