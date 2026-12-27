package com.fretoptim.demande;

import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.referentiel.CategorieMarchandise;
import com.fretoptim.referentiel.TypeCamion;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "demande_transport")
public class DemandeTransport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entreprise_id", nullable = false, updatable = false)
    private Entreprise entreprise;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "auteur_id", nullable = false, updatable = false)
    private Utilisateur auteur;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categorie_id", nullable = false)
    private CategorieMarchandise categorie;

    @Column(name = "description_marchandise", nullable = false, length = 300)
    private String descriptionMarchandise;

    @Column(name = "poids_kg", nullable = false, precision = 10, scale = 2)
    private BigDecimal poidsKg;

    @Column(name = "volume_m3", precision = 10, scale = 2)
    private BigDecimal volumeM3;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ville_depart_id", nullable = false)
    private Ville villeDepart;

    @Column(name = "adresse_depart", length = 300)
    private String adresseDepart;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ville_arrivee_id", nullable = false)
    private Ville villeArrivee;

    @Column(name = "adresse_arrivee", length = 300)
    private String adresseArrivee;

    @Column(name = "date_chargement", nullable = false)
    private LocalDate dateChargement;

    @Column(name = "date_livraison_souhaitee", nullable = false)
    private LocalDate dateLivraisonSouhaitee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "type_camion_requis_id")
    private TypeCamion typeCamionRequis;

    @Column(length = 1000)
    private String contraintes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutDemande statut = StatutDemande.PUBLIEE;

    @Column(name = "date_publication", nullable = false, updatable = false)
    private Instant datePublication = Instant.now();

    @Column(name = "date_expiration", nullable = false)
    private Instant dateExpiration;

    @Column(name = "date_annulation")
    private Instant dateAnnulation;

    /** Verrou optimiste : protège notamment l'acceptation simultanée de deux offres (RM4, lot des offres). */
    @Version
    private long version;

    protected DemandeTransport() {
        // JPA
    }

    public DemandeTransport(Entreprise entreprise, Utilisateur auteur) {
        this.entreprise = entreprise;
        this.auteur = auteur;
    }

    public void modifier(CategorieMarchandise categorie, String description, BigDecimal poidsKg, BigDecimal volumeM3,
                         Ville villeDepart, String adresseDepart, Ville villeArrivee, String adresseArrivee,
                         LocalDate dateChargement, LocalDate dateLivraisonSouhaitee, TypeCamion typeCamionRequis,
                         String contraintes, Instant dateExpiration) {
        this.categorie = categorie;
        this.descriptionMarchandise = description;
        this.poidsKg = poidsKg;
        this.volumeM3 = volumeM3;
        this.villeDepart = villeDepart;
        this.adresseDepart = adresseDepart;
        this.villeArrivee = villeArrivee;
        this.adresseArrivee = adresseArrivee;
        this.dateChargement = dateChargement;
        this.dateLivraisonSouhaitee = dateLivraisonSouhaitee;
        this.typeCamionRequis = typeCamionRequis;
        this.contraintes = contraintes;
        this.dateExpiration = dateExpiration;
    }

    public void annuler(Instant quand) {
        this.statut = StatutDemande.ANNULEE;
        this.dateAnnulation = quand;
    }

    /** Offre acceptée : la demande est attribuée (l'avancement est ensuite porté par la mission). */
    public void attribuer() {
        this.statut = StatutDemande.ATTRIBUEE;
    }

    public void cloturer() {
        this.statut = StatutDemande.CLOTUREE;
    }

    public void expirer() {
        this.statut = StatutDemande.EXPIREE;
    }

    public Long getId() {
        return id;
    }

    public Entreprise getEntreprise() {
        return entreprise;
    }

    public Utilisateur getAuteur() {
        return auteur;
    }

    public CategorieMarchandise getCategorie() {
        return categorie;
    }

    public String getDescriptionMarchandise() {
        return descriptionMarchandise;
    }

    public BigDecimal getPoidsKg() {
        return poidsKg;
    }

    public BigDecimal getVolumeM3() {
        return volumeM3;
    }

    public Ville getVilleDepart() {
        return villeDepart;
    }

    public String getAdresseDepart() {
        return adresseDepart;
    }

    public Ville getVilleArrivee() {
        return villeArrivee;
    }

    public String getAdresseArrivee() {
        return adresseArrivee;
    }

    public LocalDate getDateChargement() {
        return dateChargement;
    }

    public LocalDate getDateLivraisonSouhaitee() {
        return dateLivraisonSouhaitee;
    }

    public TypeCamion getTypeCamionRequis() {
        return typeCamionRequis;
    }

    public String getContraintes() {
        return contraintes;
    }

    public StatutDemande getStatut() {
        return statut;
    }

    public Instant getDatePublication() {
        return datePublication;
    }

    public Instant getDateExpiration() {
        return dateExpiration;
    }

    public Instant getDateAnnulation() {
        return dateAnnulation;
    }
}
