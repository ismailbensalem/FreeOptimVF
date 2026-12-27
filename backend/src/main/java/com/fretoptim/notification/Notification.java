package com.fretoptim.notification;

import com.fretoptim.compte.Entreprise;

/**
 * Événement CDI « une notification doit être envoyée ». Il est émis pendant la transaction métier,
 * mais traité seulement APRÈS sa validation (NotificationObserver) : un e-mail ne fait jamais échouer l'opération.
 * Destinataires : les utilisateurs actifs d'une entreprise, ou une adresse précise.
 */
public record Notification(Long entrepriseId, String emailDirect, String sujet, String corps) {

    public static Notification versEntreprise(Entreprise e, String sujet, String corps) {
        return new Notification(e.getId(), null, sujet, corps);
    }

    public static Notification versEmail(String email, String sujet, String corps) {
        return new Notification(null, email, sujet, corps);
    }
}
