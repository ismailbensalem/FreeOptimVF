package com.fretoptim.document;

import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.StatutValidation;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.flotte.Camion;
import com.fretoptim.flotte.Chauffeur;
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

/** Pièce justificative déposée. Le fichier est stocké hors du WAR sous un nom aléatoire (nomStockage). */
@Entity
@Table(name = "document")
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "type_document_id", nullable = false)
    private TypeDocument type;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entreprise_id", nullable = false)
    private Entreprise entreprise;

    /** Nom d'origine, uniquement pour l'affichage et le téléchargement (jamais utilisé comme chemin). */
    /** Camion concerné (pièce de cible CAMION), sinon null. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "camion_id", updatable = false)
    private Camion camion;

    /** Chauffeur concerné (pièce de cible CHAUFFEUR), sinon null. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chauffeur_id", updatable = false)
    private Chauffeur chauffeur;

    @Column(name = "nom_original", nullable = false, length = 255)
    private String nomOriginal;

    @Column(name = "nom_stockage", nullable = false, length = 64, updatable = false)
    private String nomStockage;

    /** Type détecté à partir du contenu du fichier, pas déclaré par le client. */
    @Column(name = "type_mime", nullable = false, length = 50)
    private String typeMime;

    @Column(name = "taille_octets", nullable = false)
    private long tailleOctets;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutValidation statut = StatutValidation.EN_ATTENTE;

    @Column(name = "date_depot", nullable = false, updatable = false)
    private Instant dateDepot = Instant.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deposant_id")
    private Utilisateur deposant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "validateur_id")
    private Utilisateur validateur;

    @Column(name = "date_decision")
    private Instant dateDecision;

    @Column(length = 1000)
    private String motif;

    @Version
    private long version;

    protected Document() {
        // JPA
    }

    public Document(TypeDocument type, Entreprise entreprise, Utilisateur deposant, String nomOriginal,
                    String nomStockage, String typeMime, long tailleOctets) {
        this.type = type;
        this.entreprise = entreprise;
        this.deposant = deposant;
        this.nomOriginal = nomOriginal;
        this.nomStockage = nomStockage;
        this.typeMime = typeMime;
        this.tailleOctets = tailleOctets;
    }

    /** Rattache la pièce à un camion ou à un chauffeur (au plus un des deux). */
    public void concerner(Camion camion, Chauffeur chauffeur) {
        this.camion = camion;
        this.chauffeur = chauffeur;
    }

    public Camion getCamion() {
        return camion;
    }

    public Chauffeur getChauffeur() {
        return chauffeur;
    }

    public void valider(Utilisateur admin, Instant quand) {
        this.statut = StatutValidation.VALIDE;
        this.motif = null;
        this.validateur = admin;
        this.dateDecision = quand;
    }

    public void refuser(Utilisateur admin, String motif, Instant quand) {
        this.statut = StatutValidation.REFUSE;
        this.motif = motif;
        this.validateur = admin;
        this.dateDecision = quand;
    }

    public Long getId() {
        return id;
    }

    public TypeDocument getType() {
        return type;
    }

    public Entreprise getEntreprise() {
        return entreprise;
    }

    public String getNomOriginal() {
        return nomOriginal;
    }

    public String getNomStockage() {
        return nomStockage;
    }

    public String getTypeMime() {
        return typeMime;
    }

    public long getTailleOctets() {
        return tailleOctets;
    }

    public StatutValidation getStatut() {
        return statut;
    }

    public Instant getDateDepot() {
        return dateDepot;
    }

    public Utilisateur getDeposant() {
        return deposant;
    }

    public Utilisateur getValidateur() {
        return validateur;
    }

    public Instant getDateDecision() {
        return dateDecision;
    }

    public String getMotif() {
        return motif;
    }
}
