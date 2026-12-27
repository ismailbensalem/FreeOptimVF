package com.fretoptim.compte;

import com.fretoptim.referentiel.Ville;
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
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "entreprise")
public class Entreprise {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "raison_sociale", nullable = false, length = 200)
    private String raisonSociale;

    @Column(name = "numero_rc", nullable = false, length = 50)
    private String numeroRC;

    @Column(nullable = false, length = 30)
    private String telephone;

    @Column(length = 254)
    private String email;

    @Column(length = 300)
    private String adresse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ville_id", nullable = false)
    private Ville ville;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeEntreprise type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutValidation statut = StatutValidation.EN_ATTENTE;

    @Column(name = "motif_refus", length = 1000)
    private String motifRefus;

    @Column(name = "date_decision")
    private Instant dateDecision;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "validateur_id")
    private Utilisateur validateur;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Version
    private long version;

    protected Entreprise() {
        // JPA
    }

    public Entreprise(String raisonSociale, String numeroRC, String telephone, String email,
                      String adresse, Ville ville, TypeEntreprise type) {
        this.raisonSociale = raisonSociale;
        this.numeroRC = numeroRC;
        this.telephone = telephone;
        this.email = email;
        this.adresse = adresse;
        this.ville = ville;
        this.type = type;
    }

    /** RM1 : seule une entreprise VALIDE peut publier une demande ou faire une offre. */
    public boolean estValidee() {
        return statut == StatutValidation.VALIDE;
    }

    /** Transition EN_ATTENTE → VALIDE (la vérification de l'état est faite par TransitionsValidation). */
    public void valider(Utilisateur admin, Instant quand) {
        this.statut = StatutValidation.VALIDE;
        this.motifRefus = null;
        this.validateur = admin;
        this.dateDecision = quand;
    }

    /** Transition EN_ATTENTE → REFUSE, motif obligatoire. */
    public void refuser(Utilisateur admin, String motif, Instant quand) {
        this.statut = StatutValidation.REFUSE;
        this.motifRefus = motif;
        this.validateur = admin;
        this.dateDecision = quand;
    }

    /** H15 : REFUSE → EN_ATTENTE ; l'ancien motif reste consultable dans le journal d'audit. */
    public void resoumettre() {
        this.statut = StatutValidation.EN_ATTENTE;
        this.motifRefus = null;
        this.validateur = null;
        this.dateDecision = null;
    }

    public Long getId() {
        return id;
    }

    public String getRaisonSociale() {
        return raisonSociale;
    }

    public String getNumeroRC() {
        return numeroRC;
    }

    public String getTelephone() {
        return telephone;
    }

    public String getEmail() {
        return email;
    }

    public String getAdresse() {
        return adresse;
    }

    public Ville getVille() {
        return ville;
    }

    public TypeEntreprise getType() {
        return type;
    }

    public StatutValidation getStatut() {
        return statut;
    }

    /** Réservé à l'initialisation des données de démonstration (entreprises déjà validées). */
    void forcerStatutDemo(StatutValidation statut) {
        this.statut = statut;
        this.dateDecision = Instant.now();
    }

    public String getMotifRefus() {
        return motifRefus;
    }

    public Instant getDateDecision() {
        return dateDecision;
    }

    public Utilisateur getValidateur() {
        return validateur;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public long getVersion() {
        return version;
    }
}
