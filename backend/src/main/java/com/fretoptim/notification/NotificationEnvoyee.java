package com.fretoptim.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Trace d'une notification : JOURNALISEE (mode log, aucun envoi réel), ENVOYEE (SMTP) ou ECHEC. */
@Entity
@Table(name = "notification")
public class NotificationEnvoyee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 254)
    private String destinataire;

    @Column(nullable = false, length = 200)
    private String sujet;

    @Column(nullable = false, length = 4000)
    private String corps;

    @Column(nullable = false, length = 20)
    private String statut;

    @Column(length = 500)
    private String erreur;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation = Instant.now();

    protected NotificationEnvoyee() {
        // JPA
    }

    public NotificationEnvoyee(String destinataire, String sujet, String corps, String statut, String erreur) {
        this.destinataire = destinataire;
        this.sujet = tronquer(sujet, 200);
        this.corps = tronquer(corps, 4000);
        this.statut = statut;
        this.erreur = tronquer(erreur, 500);
    }

    private static String tronquer(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    public Long getId() {
        return id;
    }

    public String getDestinataire() {
        return destinataire;
    }

    public String getSujet() {
        return sujet;
    }

    public String getCorps() {
        return corps;
    }

    public String getStatut() {
        return statut;
    }

    public String getErreur() {
        return erreur;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }
}
