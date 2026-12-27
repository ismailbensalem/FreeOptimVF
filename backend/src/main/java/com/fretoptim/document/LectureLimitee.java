package com.fretoptim.document;

import com.fretoptim.common.ApiException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Lit un flux en refusant tout ce qui dépasse la taille maximale (le fichier n'est jamais lu en entier). */
public final class LectureLimitee {

    private LectureLimitee() {
    }

    public static byte[] lire(InputStream flux, long maxOctets) {
        if (flux == null) {
            throw ApiException.badRequest("FICHIER_REQUIS", "Le fichier est obligatoire (champ « fichier »).");
        }
        try (flux) {
            ByteArrayOutputStream sortie = new ByteArrayOutputStream();
            byte[] tampon = new byte[64 * 1024];
            long total = 0;
            int lus;
            while ((lus = flux.read(tampon)) != -1) {
                total += lus;
                if (total > maxOctets) {
                    throw ApiException.badRequest("FICHIER_TROP_GROS",
                            "Le fichier dépasse la taille maximale autorisée (" + (maxOctets / (1024 * 1024)) + " Mo).");
                }
                sortie.write(tampon, 0, lus);
            }
            return sortie.toByteArray();
        } catch (IOException e) {
            throw ApiException.badRequest("FICHIER_ILLISIBLE", "Le fichier n'a pas pu être lu.");
        }
    }
}
