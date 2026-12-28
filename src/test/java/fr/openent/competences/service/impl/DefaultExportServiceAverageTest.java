package fr.openent.competences.service.impl;

import fr.openent.competences.enums.AverageRounding;
import io.vertx.core.json.JsonObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class DefaultExportServiceAverageTest {

    private JsonObject average(Object shown, Object unround) {
        return new JsonObject().put("moyenne", shown).put("unround_average", unround);
    }

    @Test
    public void auDixiemeLaValeurAffichableHistoriqueEstGardee() {
        assertEquals("12.4", DefaultExportService.displayedAverage(average(12.4, 12.37), AverageRounding.TENTH));
    }

    @Test
    public void demiPointEtUniteRepartentDeLaValeurNonArrondie() {
        assertEquals("12.5", DefaultExportService.displayedAverage(average(12.4, 12.37), AverageRounding.HALF));
        assertEquals("12", DefaultExportService.displayedAverage(average(12.4, 12.37), AverageRounding.UNIT));
        assertEquals("13", DefaultExportService.displayedAverage(average(12.8, 12.75), AverageRounding.HALF));
    }

    @Test
    public void nnEtAbsenceRestentInchanges() {
        assertEquals("NN", DefaultExportService.displayedAverage(average("NN", "NN"), AverageRounding.UNIT));
        assertNull(DefaultExportService.displayedAverage(new JsonObject(), AverageRounding.HALF));
    }

    @Test
    public void formatDeLaMoyenneDeMatiere() {
        assertEquals("12.0", DefaultExportService.formatAverage(12.0, AverageRounding.TENTH));
        assertEquals("12.5", DefaultExportService.formatAverage(12.37, AverageRounding.HALF));
        assertEquals("12", DefaultExportService.formatAverage(12.37, AverageRounding.UNIT));
    }
}
