package fr.openent.competences.utils;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Sans identifiant « base élèves » numérique, l'élève doit être signalé, pas écarté en silence. */
public class UtilsLsuTest {

    @Test
    public void un_nombre_convient() {
        assertTrue(UtilsLsu.aUnIdentifiantBaseEleves("1234567"));
    }

    @Test
    public void absent_vide_ou_texte_ne_convient_pas() {
        assertFalse(UtilsLsu.aUnIdentifiantBaseEleves(null));
        assertFalse(UtilsLsu.aUnIdentifiantBaseEleves(""));
        assertFalse(UtilsLsu.aUnIdentifiantBaseEleves("abc"));
        assertFalse(UtilsLsu.aUnIdentifiantBaseEleves("-12"));
    }
}
