package com.biocompost.app.ui.reportes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.biocompost.app.ui.reportes.ReportesViewModel.RangoFechas;

import org.junit.Test;

/**
 * Pruebas del rango de fechas por defecto del reporte "Aporte por proveedor"
 * (ReportesViewModel.RangoFechas.porDefecto). Es Java puro: no necesita Android.
 *
 * Regla: del 1 de enero del año elegido hasta el menor entre hoy y el 31 de diciembre de ese año.
 * Las fechas "yyyy-MM-dd" se comparan como texto (compareTo), igual que en el ViewModel.
 */
public class RangoFechasTest {

    /** "Hoy" fijo para que las pruebas den lo mismo cualquier día. */
    private static final String HOY = "2026-12-07";

    @Test
    public void anioActual_vaDelUnoDeEneroHastaHoy() {
        RangoFechas rango = RangoFechas.porDefecto(2026, HOY);

        assertEquals("2026-01-01", rango.desde);
        assertEquals("2026-12-07", rango.hasta);
    }

    @Test
    public void anioActual_aMitadDeAnio() {
        RangoFechas rango = RangoFechas.porDefecto(2026, "2026-06-15");

        assertEquals("2026-01-01", rango.desde);
        assertEquals("2026-06-15", rango.hasta);
    }

    @Test
    public void anioPasado_terminaEl31DeDiciembre() {
        RangoFechas rango = RangoFechas.porDefecto(2025, HOY);

        assertEquals("2025-01-01", rango.desde);
        assertEquals("2025-12-31", rango.hasta);
    }

    @Test
    public void ultimoDiaDelAnio_hoyYFinDeAnioCoinciden() {
        RangoFechas rango = RangoFechas.porDefecto(2026, "2026-12-31");

        assertEquals("2026-01-01", rango.desde);
        assertEquals("2026-12-31", rango.hasta);
    }

    @Test
    public void primerDiaDelAnio_esUnSoloDia() {
        RangoFechas rango = RangoFechas.porDefecto(2026, "2026-01-01");

        assertEquals("2026-01-01", rango.desde);
        assertEquals("2026-01-01", rango.hasta);
    }

    @Test
    public void anioQueTodaviaNoEmpieza_noQuedaInvertido() {
        // Por ejemplo, el reloj del celular está atrasado: se usa un solo día
        // para no enviar un rango invertido (la API respondería 400)
        RangoFechas rango = RangoFechas.porDefecto(2027, HOY);

        assertEquals("2027-01-01", rango.desde);
        assertEquals("2027-01-01", rango.hasta);
    }

    @Test
    public void desdeNuncaEsPosteriorAHasta() {
        for (int anio = 2020; anio <= 2030; anio++) {
            RangoFechas rango = RangoFechas.porDefecto(anio, HOY);
            assertTrue("Rango invertido en " + anio, rango.desde.compareTo(rango.hasta) <= 0);
        }
    }

    @Test
    public void enAniosQueYaEmpezaron_nuncaTerminaDespuesDeHoy() {
        for (int anio = 2020; anio <= 2026; anio++) {
            RangoFechas rango = RangoFechas.porDefecto(anio, HOY);
            assertTrue("Termina después de hoy en " + anio, rango.hasta.compareTo(HOY) <= 0);
        }
    }

    @Test
    public void fechasConElFormatoQuePideLaApi() {
        RangoFechas rango = RangoFechas.porDefecto(2026, HOY);

        assertTrue(rango.desde.matches("\\d{4}-\\d{2}-\\d{2}"));
        assertTrue(rango.hasta.matches("\\d{4}-\\d{2}-\\d{2}"));
    }

    @Test
    public void constructor_guardaLasFechasElegidasEnElCalendario() {
        RangoFechas rango = new RangoFechas("2026-03-01", "2026-03-31");

        assertEquals("2026-03-01", rango.desde);
        assertEquals("2026-03-31", rango.hasta);
    }
}
