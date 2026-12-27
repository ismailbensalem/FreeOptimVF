package com.fretoptim.document;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Types de fichiers acceptés (hypothèse H18 : PDF, JPEG, PNG).
 * Le type est déterminé par les PREMIERS OCTETS du fichier (signature), et l'extension doit
 * correspondre : un exécutable renommé en .pdf, ou un PDF renommé en .png, est refusé.
 * Classe pure, testée unitairement.
 */
public final class DetecteurTypeFichier {

    public static final String PDF = "application/pdf";
    public static final String JPEG = "image/jpeg";
    public static final String PNG = "image/png";

    private static final Map<String, Set<String>> EXTENSIONS = Map.of(
            PDF, Set.of("pdf"),
            JPEG, Set.of("jpg", "jpeg"),
            PNG, Set.of("png"));

    private static final byte[] SIG_PDF = {'%', 'P', 'D', 'F', '-'};
    private static final byte[] SIG_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] SIG_PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    private DetecteurTypeFichier() {
    }

    /** Type MIME accepté, ou vide si le contenu ou l'extension ne correspondent pas à un type autorisé. */
    public static Optional<String> detecter(byte[] contenu, String nomFichier) {
        String mime = parSignature(contenu);
        if (mime == null) {
            return Optional.empty();
        }
        String extension = extension(nomFichier);
        return EXTENSIONS.get(mime).contains(extension) ? Optional.of(mime) : Optional.empty();
    }

    private static String parSignature(byte[] c) {
        if (commencePar(c, SIG_PDF)) {
            return PDF;
        }
        if (commencePar(c, SIG_PNG)) {
            return PNG;
        }
        if (commencePar(c, SIG_JPEG)) {
            return JPEG;
        }
        return null;
    }

    private static boolean commencePar(byte[] contenu, byte[] signature) {
        if (contenu == null || contenu.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (contenu[i] != signature[i]) {
                return false;
            }
        }
        return true;
    }

    static String extension(String nomFichier) {
        if (nomFichier == null) {
            return "";
        }
        int point = nomFichier.lastIndexOf('.');
        return point < 0 ? "" : nomFichier.substring(point + 1).trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Nom d'origine nettoyé pour l'affichage : sans chemin, sans caractères de contrôle ni caractères
     * interdits sous Windows, 255 caractères au plus. Il n'est JAMAIS utilisé comme chemin de stockage.
     */
    public static String nettoyerNom(String nomFichier) {
        if (nomFichier == null || nomFichier.isBlank()) {
            return "document";
        }
        String nom = nomFichier.replace('\\', '/');
        nom = nom.substring(nom.lastIndexOf('/') + 1);
        nom = nom.replaceAll("[\\p{Cntrl}<>:\"|?*]", "_").trim();
        while (nom.startsWith(".")) {
            nom = nom.substring(1);
        }
        if (nom.isBlank()) {
            return "document";
        }
        return nom.length() > 255 ? nom.substring(nom.length() - 255) : nom;
    }
}
