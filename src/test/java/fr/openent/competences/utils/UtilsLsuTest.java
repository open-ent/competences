package fr.openent.competences.utils;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Sans identifiant « base élèves » numérique, l'élève doit être signalé, pas écarté en silence. */
public class UtilsLsuTest {

    @Test
    public void number_is_accepted() {
        assertTrue(UtilsLsu.hasPupilDatabaseId("1234567"));
    }

    @Test
    public void missing_blank_or_text_is_rejected() {
        assertFalse(UtilsLsu.hasPupilDatabaseId(null));
        assertFalse(UtilsLsu.hasPupilDatabaseId(""));
        assertFalse(UtilsLsu.hasPupilDatabaseId("abc"));
        assertFalse(UtilsLsu.hasPupilDatabaseId("-12"));
    }
}
