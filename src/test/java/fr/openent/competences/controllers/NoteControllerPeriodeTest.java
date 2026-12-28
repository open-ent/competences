package fr.openent.competences.controllers;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * GET /competences/eleve/:idEleve/moyenne : idPeriode est facultatif (null = toute l'année).
 * Avant correction, idPeriode.intValue() levait une NullPointerException sans réponse HTTP.
 */
public class NoteControllerPeriodeTest {

    @Test
    public void periodeEnEntier_absente_reste_nulle() {
        Long absente = null;
        assertNull(NoteController.periodeEnEntier(absente));
    }

    @Test
    public void periodeEnEntier_fournie_inchangee() {
        assertEquals(Integer.valueOf(3), NoteController.periodeEnEntier(3L));
    }

    /** Reproduction de la cause : l'ancien code déréférençait une période absente. */
    @Test(expected = NullPointerException.class)
    public void ancien_code_idPeriode_intValue_sur_null_levait_une_NPE() {
        Long idPeriode = null;
        idPeriode.intValue();
    }
}
