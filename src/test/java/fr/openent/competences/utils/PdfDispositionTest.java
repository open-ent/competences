package fr.openent.competences.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class PdfDispositionTest {
    @Test
    public void telechargementParDefautAffichageSurDemande() {
        assertEquals("attachment; filename=bulletin.pdf", PdfDisposition.of((String) null, "bulletin.pdf"));
        assertEquals("attachment; filename=bulletin.pdf", PdfDisposition.of("false", "bulletin.pdf"));
        assertEquals("inline", PdfDisposition.of("true", "bulletin.pdf"));
    }
}
