package com.fretoptim.mission;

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

/** RM6 : évaluation du transporteur par le chargeur, de 1 à 5, une seule fois, après livraison. */
@Entity
@Table(name = "evaluation")
public class Evaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mission_id", nullable = false, updatable = false)
    private Mission mission;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "auteur_id", nullable = false, updatable = false)
    private Utilisateur auteur;

    @Column(nullable = false, updatable = false)
    private short note;

    @Column(length = 1000, updatable = false)
    private String commentaire;

    @Column(nullable = false, updatable = false)
    private Instant date = Instant.now();

    protected Evaluation() {
        // JPA
    }

    public Evaluation(Mission mission, Utilisateur auteur, int note, String commentaire) {
        this.mission = mission;
        this.auteur = auteur;
        this.note = (short) note;
        this.commentaire = commentaire;
    }

    public Long getId() {
        return id;
    }

    public Mission getMission() {
        return mission;
    }

    public Utilisateur getAuteur() {
        return auteur;
    }

    public int getNote() {
        return note;
    }

    public String getCommentaire() {
        return commentaire;
    }

    public Instant getDate() {
        return date;
    }
}
