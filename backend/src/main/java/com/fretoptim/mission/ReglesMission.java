package com.fretoptim.mission;

import com.fretoptim.common.ApiException;
import com.fretoptim.compte.Role;

import java.util.EnumSet;
import java.util.Map;

/**
 * Machine à états des missions (CONCEPTION 6.4) et règles RM6 / D7. Classe pure, testée unitairement.
 * ATTRIBUEE → CHARGEE → EN_TRANSIT → LIVREE : transporteur ; LIVREE → CLOTUREE : chargeur (H3) ;
 * ATTRIBUEE → ANNULEE : chargeur, par l'annulation de la demande (D7, H2). Aucun retour en arrière, aucun saut.
 */
public final class ReglesMission {

    private ReglesMission() {
    }

    private record Transition(StatutMission suivant, Role role) {
    }

    private static final Map<StatutMission, Transition> SUIVANTES = Map.of(
            StatutMission.ATTRIBUEE, new Transition(StatutMission.CHARGEE, Role.TRANSPORTEUR),
            StatutMission.CHARGEE, new Transition(StatutMission.EN_TRANSIT, Role.TRANSPORTEUR),
            StatutMission.EN_TRANSIT, new Transition(StatutMission.LIVREE, Role.TRANSPORTEUR),
            StatutMission.LIVREE, new Transition(StatutMission.CLOTUREE, Role.CHARGEUR));

    /** Statut suivant possible pour ce rôle, ou null. */
    public static StatutMission suivantPour(StatutMission actuel, Role role) {
        Transition t = SUIVANTES.get(actuel);
        return t != null && t.role() == role ? t.suivant() : null;
    }

    /**
     * Vérifie une transition demandée : 409 si elle n'est pas dans la machine à états, 403 si le rôle n'est pas le bon,
     * 409 si le chauffeur n'est pas affecté pour le passage à CHARGEE (H7).
     */
    public static void verifierTransition(StatutMission actuel, StatutMission cible, Role role, boolean chauffeurAffecte) {
        Transition t = SUIVANTES.get(actuel);
        if (t == null || t.suivant() != cible) {
            throw ApiException.conflict("TRANSITION_INTERDITE",
                    "Transition interdite : " + actuel + " → " + cible + ".");
        }
        if (t.role() != role) {
            throw ApiException.forbidden("ACCES_INTERDIT", "Seul le " + (t.role() == Role.CHARGEUR ? "chargeur" : "transporteur")
                    + " peut passer la mission au statut " + cible + ".");
        }
        if (cible == StatutMission.CHARGEE && !chauffeurAffecte) {
            throw ApiException.conflict("CHAUFFEUR_REQUIS", "Affectez un chauffeur validé avant de déclarer le chargement (H7).");
        }
    }

    /** D7 : annulation seulement avant CHARGÉE, c'est-à-dire quand la mission est encore ATTRIBUEE. */
    public static void verifierAnnulation(StatutMission statut) {
        if (statut != StatutMission.ATTRIBUEE) {
            throw ApiException.conflict("ANNULATION_IMPOSSIBLE",
                    "Annulation impossible : la marchandise est déjà chargée ou la mission est terminée (statut " + statut + ").");
        }
    }

    /** Le chauffeur peut être affecté ou changé tant que le chargement n'a pas eu lieu. */
    public static void verifierAffectationChauffeur(StatutMission statut) {
        if (statut != StatutMission.ATTRIBUEE) {
            throw ApiException.conflict("TRANSITION_INTERDITE", "Le chauffeur ne peut plus être changé (statut " + statut + ").");
        }
    }

    /** RM6 : évaluation uniquement après livraison. */
    public static void verifierEvaluationPossible(StatutMission statut) {
        if (!EnumSet.of(StatutMission.LIVREE, StatutMission.CLOTUREE).contains(statut)) {
            throw ApiException.conflict("EVALUATION_PREMATUREE", "L'évaluation n'est possible qu'après la livraison (statut " + statut + ").");
        }
    }

    /** RM6 : note entière de 1 à 5. */
    public static void verifierNote(Integer note) {
        if (note == null || note < 1 || note > 5) {
            throw ApiException.badRequest("NOTE_INVALIDE", "La note doit être un entier de 1 à 5.");
        }
    }
}
