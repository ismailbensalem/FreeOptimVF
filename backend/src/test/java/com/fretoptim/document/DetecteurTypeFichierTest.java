package com.fretoptim.document;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DetecteurTypeFichierTest {

    static final byte[] PDF = "%PDF-1.7\n%âãÏÓ\n1 0 obj".getBytes(StandardCharsets.ISO_8859_1);
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};
    static final byte[] EXE = {'M', 'Z', (byte) 0x90, 0, 3, 0, 0, 0};

    @Test
    void typesAutorisesAvecLaBonneExtension() {
        assertEquals(Optional.of("application/pdf"), DetecteurTypeFichier.detecter(PDF, "registre.pdf"));
        assertEquals(Optional.of("application/pdf"), DetecteurTypeFichier.detecter(PDF, "REGISTRE.PDF"));
        assertEquals(Optional.of("image/png"), DetecteurTypeFichier.detecter(PNG, "scan.png"));
        assertEquals(Optional.of("image/jpeg"), DetecteurTypeFichier.detecter(JPEG, "photo.jpg"));
        assertEquals(Optional.of("image/jpeg"), DetecteurTypeFichier.detecter(JPEG, "photo.JPEG"));
    }

    @Test
    void executableRenommeEnPdfRefuse() {
        assertTrue(DetecteurTypeFichier.detecter(EXE, "facture.pdf").isEmpty());
        assertTrue(DetecteurTypeFichier.detecter("juste du texte".getBytes(StandardCharsets.UTF_8), "note.pdf").isEmpty());
    }

    @Test
    void extensionQuiNeCorrespondPasAuContenuRefusee() {
        assertTrue(DetecteurTypeFichier.detecter(PDF, "image.png").isEmpty());
        assertTrue(DetecteurTypeFichier.detecter(PNG, "doc.pdf").isEmpty());
        assertTrue(DetecteurTypeFichier.detecter(PDF, "registre.pdf.exe").isEmpty());
        assertTrue(DetecteurTypeFichier.detecter(PDF, "sans-extension").isEmpty());
        assertTrue(DetecteurTypeFichier.detecter(PDF, null).isEmpty());
    }

    @Test
    void contenuVideOuTropCourtRefuse() {
        assertTrue(DetecteurTypeFichier.detecter(new byte[0], "a.pdf").isEmpty());
        assertTrue(DetecteurTypeFichier.detecter(new byte[]{'%', 'P'}, "a.pdf").isEmpty());
        assertTrue(DetecteurTypeFichier.detecter(null, "a.pdf").isEmpty());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "registre.pdf                 | registre.pdf",
            "C:\\Users\\x\\registre.pdf   | registre.pdf",
            "../../etc/passwd             | passwd",
            "..\\..\\windows\\win.ini     | win.ini",
            ".htaccess                    | htaccess",
    })
    void nomNettoyeSansCheminNiCaracteresDangereux(String brut, String attendu) {
        assertEquals(attendu, DetecteurTypeFichier.nettoyerNom(brut));
    }

    @Test
    void caracteresInterditsSousWindowsRemplaces() {
        assertEquals("a_b_c_d_e_f_g_.pdf", DetecteurTypeFichier.nettoyerNom("a<b>c:d\"e|f?g*.pdf"));
        assertEquals("ligne_suivante.pdf", DetecteurTypeFichier.nettoyerNom("ligne\nsuivante.pdf"));
    }

    @Test
    void nomVideOuAbsentRemplace() {
        assertEquals("document", DetecteurTypeFichier.nettoyerNom(null));
        assertEquals("document", DetecteurTypeFichier.nettoyerNom("   "));
        assertEquals("document", DetecteurTypeFichier.nettoyerNom("..."));
        assertEquals(255, DetecteurTypeFichier.nettoyerNom("x".repeat(400) + ".pdf").length());
        assertTrue(DetecteurTypeFichier.nettoyerNom("x".repeat(400) + ".pdf").endsWith(".pdf"));
    }
}
