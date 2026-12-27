package com.fretoptim.mission;

import com.fretoptim.compte.Utilisateur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** Une ligne par changement de statut d'une mission (date, auteur, commentaire). */
@Entity
@Table(name = "historique_statut")
public class HistoriqueStatut {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mission_id", nullable = false, updatable = false)
    private Mission mission;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_avant", length = 20, updatable = false)
    private StatutMission statutAvant;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_apres", nullable = false, length = 20, updatable = false)
    private StatutMission statutApres;

    @Column(name = "date_heure", nullable = false, updatable = false)
    private Instant dateHeure = Instant.now();

    @Column(length = 1000, updatable = false)
    private String commentaire;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "auteur_id", updatable = false)
    private Utilisateur auteur;

    protected HistoriqueStatut() {
        // JPA
    }

    public HistoriqueStatut(Mission mission, StatutMission avant, StatutMission apres, String commentaire, Utilisateur auteur) {
        this.mission = mission;
        this.statutAvant = avant;
        this.statutApres = apres;
        this.commentaire = commentaire;
        this.auteur = auteur;
    }

    public Long getId() {
        return id;
    }

    public StatutMission getStatutAvant() {
        return statutAvant;
    }

    public StatutMission getStatutApres() {
        return statutApres;
    }

    public Instant getDateHeure() {
        return dateHeure;
    }

    public String getCommentaire() {
        return commentaire;
    }

    public Utilisateur getAuteur() {
        return auteur;
    }
}
