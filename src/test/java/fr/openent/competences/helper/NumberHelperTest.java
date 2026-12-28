package fr.openent.competences.helper;

import fr.openent.competences.enums.AverageRounding;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NumberHelperTest {

    @Test
    public void auDixiemeResteLeComportementHistorique() {
        assertEquals(12.4, NumberHelper.roundAverage(12.37, AverageRounding.TENTH), 0.0);
        assertEquals(NumberHelper.roundUpTenth(9.949), NumberHelper.roundAverage(9.949, AverageRounding.TENTH), 0.0);
    }

    @Test
    public void auDemiPoint() {
        assertEquals(12.5, NumberHelper.roundAverage(12.37, AverageRounding.HALF), 0.0);
        assertEquals(12.0, NumberHelper.roundAverage(12.24, AverageRounding.HALF), 0.0);
        assertEquals(13.0, NumberHelper.roundAverage(12.75, AverageRounding.HALF), 0.0);
        assertEquals(20.0, NumberHelper.roundAverage(19.8, AverageRounding.HALF), 0.0);
    }

    @Test
    public void aLUnite() {
        assertEquals(12.0, NumberHelper.roundAverage(12.37, AverageRounding.UNIT), 0.0);
        assertEquals(13.0, NumberHelper.roundAverage(12.5, AverageRounding.UNIT), 0.0);
        assertEquals(0.0, NumberHelper.roundAverage(0.4, AverageRounding.UNIT), 0.0);
    }

    @Test
    public void lectureDuModeToleranteEtControleDeSaisie() {
        assertEquals(AverageRounding.HALF, AverageRounding.fromString(" half "));
        assertEquals(AverageRounding.TENTH, AverageRounding.fromString(null));
        assertEquals(AverageRounding.TENTH, AverageRounding.fromString("n'importe quoi"));
        assertTrue(AverageRounding.isValid("UNIT"));
        assertFalse(AverageRounding.isValid("QUART"));
        assertFalse(AverageRounding.isValid(null));
    }
}
