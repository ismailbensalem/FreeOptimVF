package com.fretoptim.document;

import com.fretoptim.config.AppConfig;
import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Stockage des pièces justificatives dans FRETOPTIM_UPLOAD_DIR (hors du WAR, jamais servi directement).
 * - nom de fichier aléatoire (UUID), sans lien avec le nom envoyé par l'utilisateur ;
 * - écriture atomique (fichier temporaire puis renommage) ;
 * - si la transaction JTA en cours est annulée, le fichier écrit est supprimé.
 */
@ApplicationScoped
public class StockageFichiers {

    private static final Logger LOG = Logger.getLogger(StockageFichiers.class.getName());

    @Inject
    AppConfig config;

    @Resource
    TransactionSynchronizationRegistry transactions;

    /** Enregistre le contenu et renvoie le nom de stockage. */
    public String enregistrer(byte[] contenu) {
        String nom = UUID.randomUUID().toString().replace("-", "");
        Path cible = chemin(nom);
        try {
            Files.createDirectories(cible.getParent());
            Path temporaire = Files.createTempFile(cible.getParent(), "depot-", ".tmp");
            Files.write(temporaire, contenu);
            Files.move(temporaire, cible, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Écriture du fichier impossible", e);
        }
        supprimerSiAnnulation(cible);
        return nom;
    }

    /** Chemin du fichier ; le nom doit être un nom de stockage valide (32 caractères hexadécimaux). */
    public Path chemin(String nomStockage) {
        if (nomStockage == null || !nomStockage.matches("[0-9a-f]{32}")) {
            throw new IllegalArgumentException("Nom de stockage invalide");
        }
        Path racine = config.uploadDir();
        Path fichier = racine.resolve(nomStockage.substring(0, 2)).resolve(nomStockage).normalize();
        if (!fichier.startsWith(racine)) {
            throw new IllegalArgumentException("Chemin hors du dossier de stockage");
        }
        return fichier;
    }

    private void supprimerSiAnnulation(Path fichier) {
        if (transactions == null || transactions.getTransactionKey() == null) {
            return;
        }
        transactions.registerInterposedSynchronization(new Synchronization() {
            @Override
            public void beforeCompletion() {
                // rien
            }

            @Override
            public void afterCompletion(int statut) {
                if (statut != Status.STATUS_COMMITTED) {
                    try {
                        Files.deleteIfExists(fichier);
                    } catch (IOException e) {
                        LOG.log(Level.WARNING, "Fichier orphelin non supprimé : " + fichier.getFileName(), e);
                    }
                }
            }
        });
    }
}
