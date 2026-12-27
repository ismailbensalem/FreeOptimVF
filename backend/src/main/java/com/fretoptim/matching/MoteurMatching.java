package com.fretoptim.matching;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Moteur de matching V1 : règles explicites, déterministes et testables (cahier 3.5, RM2, RM3 ; CONCEPTION 9.1).
 * Aucune IA. Classe pure, sans accès à la base : testée unitairement (MoteurMatchingTest).
 */
public final class MoteurMatching {

    private MoteurMatching() {
    }

    /** Données de la demande utiles au matching. */
    public record Demande(Long categorieId, Set<Long> typesCompatibles, Long typeRequisId, BigDecimal poidsKg,
                          BigDecimal volumeM3, Long villeDepartId, Long villeArriveeId,
                          LocalDate dateChargement, LocalDate dateLivraison) {
    }

    /** Disponibilité publiée pour le camion. */
    public record Dispo(Long id, Long villeDepartId, Long villeDestinationId, LocalDate debut, LocalDate fin,
                        BigDecimal capaciteDisponibleKg) {
    }

    /** Période déjà réservée par une mission non annulée (bornes incluses, H13). */
    public record Periode(LocalDate debut, LocalDate fin) {
    }

    /** Données du camion et de son entreprise. */
    public record Camion(Long id, Long typeCamionId, String typeLibelle, BigDecimal capaciteKg, BigDecimal volumeM3,
                         boolean actif, boolean entrepriseValidee, List<String> piecesManquantes,
                         List<Dispo> disponibilites, List<Periode> missions) {
    }

    /** Résultat d'un critère : code (C1…C6), libellé, OK ou non, explication. */
    public record Critere(String code, String libelle, boolean ok, String detail) {
    }

    /** Évaluation d'un camion : compatible si tous les critères sont OK ; disponibilité retenue (ou null). */
    public record Evaluation(Long camionId, boolean compatible, Long disponibiliteId, List<Critere> criteres) {
    }

    /** H13 : deux périodes se chevauchent si elles ont au moins un jour en commun (bornes incluses). */
    public static boolean chevauche(LocalDate debutA, LocalDate finA, LocalDate debutB, LocalDate finB) {
        return !debutA.isAfter(finB) && !debutB.isAfter(finA);
    }

    /**
     * Évalue un camion pour une demande. Pour chaque disponibilité du camion, les critères sont calculés ;
     * la disponibilité retenue est celle qui satisfait le plus de critères (la première compatible si elle existe).
     */
    public static Evaluation evaluer(Demande d, Camion c, LocalDate aujourdhui) {
        List<List<Critere>> candidats = new ArrayList<>();
        if (c.disponibilites().isEmpty()) {
            candidats.add(criteres(d, c, null, aujourdhui));
        } else {
            for (Dispo dispo : c.disponibilites()) {
                candidats.add(criteres(d, c, dispo, aujourdhui));
            }
        }
        int meilleur = 0;
        for (int i = 1; i < candidats.size(); i++) {
            if (nbOk(candidats.get(i)) > nbOk(candidats.get(meilleur))) {
                meilleur = i;
            }
        }
        List<Critere> retenus = candidats.get(meilleur);
        boolean compatible = retenus.stream().allMatch(Critere::ok);
        Long dispoId = c.disponibilites().isEmpty() ? null : c.disponibilites().get(meilleur).id();
        return new Evaluation(c.id(), compatible, compatible ? dispoId : null, retenus);
    }

    private static long nbOk(List<Critere> l) {
        return l.stream().filter(Critere::ok).count();
    }

    private static List<Critere> criteres(Demande d, Camion c, Dispo dispo, LocalDate aujourdhui) {
        List<Critere> l = new ArrayList<>();

        // C1 — type de camion compatible avec la catégorie (et égal au type exigé s'il y en a un)
        boolean typeCategorie = d.typesCompatibles().contains(c.typeCamionId());
        boolean typeExige = d.typeRequisId() == null || Objects.equals(d.typeRequisId(), c.typeCamionId());
        l.add(new Critere("C1", "Type de camion", typeCategorie && typeExige,
                !typeCategorie ? c.typeLibelle() + " n'est pas compatible avec la catégorie de marchandise"
                        : !typeExige ? "La demande exige un autre type de camion"
                        : c.typeLibelle() + " compatible"));

        // C2 — capacité utile (et volume si la demande en indique un)
        boolean capaciteCamion = c.capaciteKg().compareTo(d.poidsKg()) >= 0;
        boolean capaciteDispo = dispo == null || dispo.capaciteDisponibleKg().compareTo(d.poidsKg()) >= 0;
        boolean volume = d.volumeM3() == null || c.volumeM3().compareTo(d.volumeM3()) >= 0;
        String detailCapacite;
        if (!capaciteCamion) {
            detailCapacite = "Capacité du camion " + kg(c.capaciteKg()) + " < poids demandé " + kg(d.poidsKg());
        } else if (!capaciteDispo) {
            detailCapacite = "Capacité disponible " + kg(dispo.capaciteDisponibleKg()) + " < poids demandé " + kg(d.poidsKg());
        } else if (!volume) {
            detailCapacite = "Volume du camion " + c.volumeM3().stripTrailingZeros().toPlainString() + " m³ < volume demandé "
                    + d.volumeM3().stripTrailingZeros().toPlainString() + " m³";
        } else {
            detailCapacite = kg(dispo == null ? c.capaciteKg() : dispo.capaciteDisponibleKg()) + " disponibles pour " + kg(d.poidsKg());
        }
        l.add(new Critere("C2", "Capacité", capaciteCamion && capaciteDispo && volume, detailCapacite));

        // C3 — ville : départ de la disponibilité = départ de la demande ; destination éventuelle = arrivée
        if (dispo == null) {
            l.add(new Critere("C3", "Ville de départ et trajet", false, "Aucune disponibilité publiée pour ce camion"));
            l.add(new Critere("C4", "Dates", false, "Aucune disponibilité publiée pour ce camion"));
        } else {
            boolean depart = Objects.equals(dispo.villeDepartId(), d.villeDepartId());
            boolean destination = dispo.villeDestinationId() == null || Objects.equals(dispo.villeDestinationId(), d.villeArriveeId());
            l.add(new Critere("C3", "Ville de départ et trajet", depart && destination,
                    !depart ? "La disponibilité part d'une autre ville"
                            : !destination ? "La destination souhaitée du transporteur est une autre ville"
                            : "Départ et trajet compatibles"));

            // C4 — dates : chargement dans la période de disponibilité, disponibilité non terminée
            boolean nonExpiree = !dispo.fin().isBefore(aujourdhui);
            boolean dansPeriode = !d.dateChargement().isBefore(dispo.debut()) && !d.dateChargement().isAfter(dispo.fin());
            l.add(new Critere("C4", "Dates", nonExpiree && dansPeriode,
                    !nonExpiree ? "Disponibilité terminée le " + dispo.fin()
                            : !dansPeriode ? "Chargement le " + d.dateChargement() + " hors de la disponibilité ("
                            + dispo.debut() + " – " + dispo.fin() + ")"
                            : "Chargement le " + d.dateChargement() + " dans la disponibilité"));
        }

        // C5 — camion libre : état ACTIF et aucune mission qui chevauche la période de la demande (RM3)
        Periode conflit = c.missions().stream()
                .filter(p -> chevauche(p.debut(), p.fin(), d.dateChargement(), d.dateLivraison()))
                .min(Comparator.comparing(Periode::debut)).orElse(null);
        l.add(new Critere("C5", "Camion libre", c.actif() && conflit == null,
                !c.actif() ? "Camion marqué indisponible"
                        : conflit != null ? "Déjà réservé du " + conflit.debut() + " au " + conflit.fin()
                        : "Aucune mission sur la période"));

        // C6 — statut administratif : entreprise validée et pièces obligatoires du camion validées
        boolean pieces = c.piecesManquantes().isEmpty();
        l.add(new Critere("C6", "Statut administratif", c.entrepriseValidee() && pieces,
                !c.entrepriseValidee() ? "Entreprise du transporteur non validée"
                        : !pieces ? "Pièces du camion manquantes ou non validées : " + String.join(", ", c.piecesManquantes())
                        : "Entreprise validée, pièces du camion en règle"));
        return l;
    }

    private static String kg(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString() + " kg";
    }
}
