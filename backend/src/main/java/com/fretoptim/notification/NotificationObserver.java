package com.fretoptim.notification;

import jakarta.annotation.Resource;
import jakarta.enterprise.concurrent.ManagedExecutorService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.inject.Inject;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Traite les notifications APRÈS la validation de la transaction métier (AFTER_SUCCESS), en arrière-plan.
 * Si la transaction est annulée, aucune notification n'est envoyée ; si l'envoi échoue, l'opération reste validée.
 */
@ApplicationScoped
public class NotificationObserver {

    private static final Logger LOG = Logger.getLogger(NotificationObserver.class.getName());

    @Resource
    ManagedExecutorService executor;

    @Inject
    NotificationService service;

    void apresValidation(@Observes(during = TransactionPhase.AFTER_SUCCESS) Notification n) {
        try {
            executor.submit(() -> {
                try {
                    service.envoyer(n);
                } catch (RuntimeException e) {
                    LOG.log(Level.WARNING, "Notification non traitée : " + n.sujet(), e);
                }
            });
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Notification non planifiée : " + n.sujet(), e);
        }
    }
}
