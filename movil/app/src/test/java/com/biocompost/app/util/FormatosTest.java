package com.biocompost.app.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.TimeZone;

/** Pruebas de los formatos de pantalla (formato de Colombia: coma decimal y punto de miles). */
public class FormatosTest {

    /** 5 de octubre de 2026 a las 00:00 UTC, en milisegundos. */
    private static final long CINCO_OCT_2026_UTC = 1_791_158_400_000L;

    // ------------------------------------------------------------------
    // Fechas
    // ------------------------------------------------------------------

    @Test
    public void fecha_soloFecha() {
        assertEquals("05/10/2026", Formatos.fecha("2026-10-05"));
    }

    @Test
    public void fecha_conHora_comoLasDelDashboard() {
        assertEquals("05/10/2026", Formatos.fecha("2026-10-05T14:30:00"));
        assertEquals("31/12/2026", Formatos.fecha("2026-12-31T23:59:59"));
    }

    @Test
    public void fecha_nullOVacia() {
        assertEquals("—", Formatos.fecha(null));
        assertEquals("—", Formatos.fecha(""));
        assertEquals("—", Formatos.fecha("   "));
    }

    @Test
    public void fecha_formatoDesconocido_seMuestraTalCual() {
        assertEquals("ayer", Formatos.fecha("ayer"));
    }

    @Test
    public void mes() {
        assertEquals("oct 2026", Formatos.mes("2026-10"));
        assertEquals("ene 2026", Formatos.mes("2026-01"));
        assertEquals("dic 2025", Formatos.mes("2025-12-01"));
        assertEquals("—", Formatos.mes(null));
        assertEquals("2026-13", Formatos.mes("2026-13"));
    }

    @Test
    public void hoyIso_tieneFormatoDeLaApi() {
        assertTrue(Formatos.hoyIso().matches("\\d{4}-\\d{2}-\\d{2}"));
    }

    @Test
    public void isoDesdeUtcMillis() {
        assertEquals("1970-01-01", Formatos.isoDesdeUtcMillis(0L));
        assertEquals("2026-10-05", Formatos.isoDesdeUtcMillis(CINCO_OCT_2026_UTC));
    }

    @Test
    public void isoDesdeUtcMillis_noDependeDeLaZonaDelCelular() {
        TimeZone original = TimeZone.getDefault();
        try {
            // 23:00 UTC del 5 de octubre ya es 6 de octubre en Tokio y sigue siendo 5 en Bogotá
            long nocheUtc = CINCO_OCT_2026_UTC + 23L * 60 * 60 * 1000;
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"));
            assertEquals("2026-10-05", Formatos.isoDesdeUtcMillis(nocheUtc));
            TimeZone.setDefault(TimeZone.getTimeZone("America/Bogota"));
            assertEquals("2026-10-05", Formatos.isoDesdeUtcMillis(nocheUtc));
        } finally {
            TimeZone.setDefault(original);
        }
    }

    // ------------------------------------------------------------------
    // Números
    // ------------------------------------------------------------------

    @Test
    public void kg() {
        assertEquals("1.234,5 kg", Formatos.kg(1234.5));
        assertEquals("125,75 kg", Formatos.kg(125.75));
        assertEquals("0 kg", Formatos.kg(0.0));
        assertEquals("—", Formatos.kg(null));
    }

    @Test
    public void toneladas() {
        assertEquals("40,37 t", Formatos.toneladas(40.3725));
        assertEquals("1.250 t", Formatos.toneladas(1250.0));
        assertEquals("—", Formatos.toneladas(null));
    }

    @Test
    public void porcentaje() {
        assertEquals("34,8 %", Formatos.porcentaje(34.83));
        assertEquals("100 %", Formatos.porcentaje(100.0));
        assertEquals("—", Formatos.porcentaje(null));
    }

    @Test
    public void entero() {
        assertEquals("12.345", Formatos.entero(12345));
        assertEquals("0", Formatos.entero(0));
        assertEquals("—", Formatos.entero(null));
    }

    @Test
    public void numero() {
        assertEquals("1.234,57", Formatos.numero(1234.567, 2));
        assertEquals("2", Formatos.numero(2.0, 2));
        assertEquals("1.000.000", Formatos.numero(1_000_000.0, 0));
        assertEquals("-3,5", Formatos.numero(-3.5, 1));
        assertEquals("0", Formatos.numero(-0.01, 1));
        assertEquals("—", Formatos.numero(null, 2));
        assertEquals("—", Formatos.numero(Double.NaN, 2));
    }

    // ------------------------------------------------------------------
    // Códigos de la base de datos
    // ------------------------------------------------------------------

    @Test
    public void etiquetaFase() {
        assertEquals("Mesofílica", Formatos.etiquetaFase("MESOFILICA"));
        assertEquals("Termofílica", Formatos.etiquetaFase("TERMOFILICA"));
        assertEquals("Enfriamiento", Formatos.etiquetaFase("ENFRIAMIENTO"));
        assertEquals("Maduración", Formatos.etiquetaFase("MADURACION"));
        assertEquals("Finalizada", Formatos.etiquetaFase("FINALIZADA"));
        assertEquals("—", Formatos.etiquetaFase(null));
    }

    @Test
    public void etiqueta() {
        assertEquals("Plaza de mercado", Formatos.etiqueta("PLAZA_MERCADO"));
        assertEquals("Frutas", Formatos.etiqueta("FRUTAS"));
        assertEquals("Estiércol", Formatos.etiqueta("ESTIERCOL"));
        assertEquals("Estándar", Formatos.etiqueta("ESTANDAR"));
        assertEquals("Apto", Formatos.etiqueta("APTO"));
        assertEquals("—", Formatos.etiqueta(null));
        assertEquals("—", Formatos.etiqueta(""));
    }
}
