package com.biocompost.app.ui.pilas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.biocompost.app.data.remote.dto.MonitoreoRequest;

import org.junit.Test;

import java.util.Arrays;
import java.util.Map;

/**
 * Pruebas de MonitoreoValidador: el caso válido y cada regla de backend/schemas/monitoreo.py
 * y backend/services/monitoreos_service.py.
 *
 * "Hoy" es una fecha fija (no la del computador) para que las pruebas den siempre lo mismo.
 */
public class MonitoreoValidadorTest {

    private static final String HOY = "2026-12-07";
    private static final String INICIO_PILA = "2026-10-05";

    /** Una medición válida: cada prueba cambia solo el dato que quiere revisar. */
    private static MonitoreoRequest valida() {
        MonitoreoRequest datos = new MonitoreoRequest();
        datos.idPila = 3;
        datos.fechaMonitoreo = "2026-12-01";
        datos.temperatura = 55.5;
        datos.humedad = 50.0;
        datos.ph = 7.2;
        datos.volteo = "S";
        datos.observaciones = "Olor normal";
        return datos;
    }

    private static Map<String, String> validar(MonitoreoRequest datos) {
        return MonitoreoValidador.validar(datos, HOY, INICIO_PILA);
    }

    /** Texto de n letras "a". */
    private static String texto(int n) {
        char[] letras = new char[n];
        Arrays.fill(letras, 'a');
        return new String(letras);
    }

    // ------------------------------------------------------------------
    // Casos válidos
    // ------------------------------------------------------------------

    @Test
    public void medicionCompleta_esValida() {
        assertTrue(validar(valida()).isEmpty());
    }

    @Test
    public void soloObligatorios_esValida() {
        MonitoreoRequest datos = valida();
        datos.ph = null;
        datos.volteo = null; // el backend usa "N"
        datos.observaciones = null;
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void sinDatos_reportaLosObligatorios() {
        Map<String, String> errores = MonitoreoValidador.validar(null, HOY, INICIO_PILA);
        assertEquals(Arrays.asList("id_pila", "fecha_monitoreo", "temperatura", "humedad"),
                Arrays.asList(errores.keySet().toArray(new String[0])));
        assertEquals("Campo obligatorio", errores.get("temperatura"));
    }

    // ------------------------------------------------------------------
    // id_pila
    // ------------------------------------------------------------------

    @Test
    public void idPila_obligatorio() {
        MonitoreoRequest datos = valida();
        datos.idPila = null;
        assertEquals("Campo obligatorio", validar(datos).get("id_pila"));
    }

    @Test
    public void idPila_mayorQueCero() {
        MonitoreoRequest datos = valida();
        datos.idPila = 0;
        assertEquals("Debe ser mayor que 0", validar(datos).get("id_pila"));
        datos.idPila = -1;
        assertEquals("Debe ser mayor que 0", validar(datos).get("id_pila"));
    }

    // ------------------------------------------------------------------
    // fecha_monitoreo
    // ------------------------------------------------------------------

    @Test
    public void fecha_obligatoria() {
        MonitoreoRequest datos = valida();
        datos.fechaMonitoreo = null;
        assertEquals("Campo obligatorio", validar(datos).get("fecha_monitoreo"));
        datos.fechaMonitoreo = "   ";
        assertEquals("Campo obligatorio", validar(datos).get("fecha_monitoreo"));
    }

    @Test
    public void fecha_conFormatoDistinto_noEsValida() {
        MonitoreoRequest datos = valida();
        datos.fechaMonitoreo = "01/12/2026";
        assertEquals(MonitoreoValidador.FECHA_NO_VALIDA, validar(datos).get("fecha_monitoreo"));
    }

    @Test
    public void fecha_queNoExiste_noEsValida() {
        MonitoreoRequest datos = valida();
        datos.fechaMonitoreo = "2026-02-30";
        assertEquals(MonitoreoValidador.FECHA_NO_VALIDA, validar(datos).get("fecha_monitoreo"));
    }

    @Test
    public void fecha_conHoraOTextoDeMas_noEsValida() {
        MonitoreoRequest datos = valida();
        datos.fechaMonitoreo = "2026-12-01T08:30:00";
        assertEquals(MonitoreoValidador.FECHA_NO_VALIDA, validar(datos).get("fecha_monitoreo"));
        datos.fechaMonitoreo = "2026-12-01x";
        assertEquals(MonitoreoValidador.FECHA_NO_VALIDA, validar(datos).get("fecha_monitoreo"));
    }

    @Test
    public void fecha_futura_noSePermite() {
        MonitoreoRequest datos = valida();
        datos.fechaMonitoreo = "2026-12-08";
        assertEquals("La fecha no puede ser posterior a hoy", validar(datos).get("fecha_monitoreo"));
    }

    @Test
    public void fecha_deHoy_esValida() {
        MonitoreoRequest datos = valida();
        datos.fechaMonitoreo = HOY;
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void fecha_anteriorAlInicioDeLaPila_noSePermite() {
        MonitoreoRequest datos = valida();
        datos.fechaMonitoreo = "2026-10-04";
        assertEquals("La fecha del monitoreo es anterior a la fecha de inicio de la pila",
                validar(datos).get("fecha_monitoreo"));
    }

    @Test
    public void fecha_igualAlInicioDeLaPila_esValida() {
        MonitoreoRequest datos = valida();
        datos.fechaMonitoreo = INICIO_PILA;
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void fecha_inicioConHora_seComparaSoloLaFecha() {
        MonitoreoRequest datos = valida();
        datos.fechaMonitoreo = INICIO_PILA;
        assertTrue(MonitoreoValidador.validar(datos, HOY, "2026-10-05T08:30:00").isEmpty());
        datos.fechaMonitoreo = "2026-10-04";
        assertTrue(MonitoreoValidador.validar(datos, HOY, "2026-10-05T08:30:00").containsKey("fecha_monitoreo"));
    }

    @Test
    public void fecha_sinInicioConocido_noRevisaEsaRegla() {
        MonitoreoRequest datos = valida();
        datos.fechaMonitoreo = "2020-01-01";
        assertTrue(MonitoreoValidador.validar(datos, HOY, null).isEmpty());
    }

    // ------------------------------------------------------------------
    // temperatura (0 a 90, obligatoria)
    // ------------------------------------------------------------------

    @Test
    public void temperatura_obligatoria() {
        MonitoreoRequest datos = valida();
        datos.temperatura = null;
        assertEquals("Campo obligatorio", validar(datos).get("temperatura"));
    }

    @Test
    public void temperatura_fueraDelRangoValido() {
        MonitoreoRequest datos = valida();
        datos.temperatura = -0.5;
        assertEquals("Debe ser mayor o igual a 0", validar(datos).get("temperatura"));
        datos.temperatura = 90.1;
        assertEquals("Debe ser menor o igual a 90", validar(datos).get("temperatura"));
    }

    @Test
    public void temperatura_losLimitesSonValidos() {
        MonitoreoRequest datos = valida();
        datos.temperatura = 0.0;
        assertTrue(validar(datos).isEmpty());
        datos.temperatura = 90.0;
        assertTrue(validar(datos).isEmpty());
    }

    // ------------------------------------------------------------------
    // humedad (0 a 100, obligatoria)
    // ------------------------------------------------------------------

    @Test
    public void humedad_obligatoria() {
        MonitoreoRequest datos = valida();
        datos.humedad = null;
        assertEquals("Campo obligatorio", validar(datos).get("humedad"));
    }

    @Test
    public void humedad_fueraDelRangoValido() {
        MonitoreoRequest datos = valida();
        datos.humedad = -1.0;
        assertEquals("Debe ser mayor o igual a 0", validar(datos).get("humedad"));
        datos.humedad = 100.5;
        assertEquals("Debe ser menor o igual a 100", validar(datos).get("humedad"));
    }

    @Test
    public void humedad_losLimitesSonValidos() {
        MonitoreoRequest datos = valida();
        datos.humedad = 0.0;
        assertTrue(validar(datos).isEmpty());
        datos.humedad = 100.0;
        assertTrue(validar(datos).isEmpty());
    }

    // ------------------------------------------------------------------
    // ph (opcional, 0 a 14)
    // ------------------------------------------------------------------

    @Test
    public void ph_fueraDelRangoValido() {
        MonitoreoRequest datos = valida();
        datos.ph = -0.1;
        assertEquals("Debe ser mayor o igual a 0", validar(datos).get("ph"));
        datos.ph = 14.1;
        assertEquals("Debe ser menor o igual a 14", validar(datos).get("ph"));
    }

    @Test
    public void ph_losLimitesSonValidos() {
        MonitoreoRequest datos = valida();
        datos.ph = 0.0;
        assertTrue(validar(datos).isEmpty());
        datos.ph = 14.0;
        assertTrue(validar(datos).isEmpty());
    }

    // ------------------------------------------------------------------
    // volteo ("S" o "N") y observaciones (máximo 400)
    // ------------------------------------------------------------------

    @Test
    public void volteo_soloSoN() {
        MonitoreoRequest datos = valida();
        datos.volteo = "N";
        assertTrue(validar(datos).isEmpty());
        datos.volteo = "X";
        assertEquals("Valor no permitido. Opciones: 'S' o 'N'", validar(datos).get("volteo"));
        datos.volteo = "";
        assertEquals("Valor no permitido. Opciones: 'S' o 'N'", validar(datos).get("volteo"));
        datos.volteo = "s"; // en minúscula tampoco: el backend compara el texto exacto
        assertEquals("Valor no permitido. Opciones: 'S' o 'N'", validar(datos).get("volteo"));
    }

    @Test
    public void observaciones_maximo400Caracteres() {
        MonitoreoRequest datos = valida();
        datos.observaciones = texto(400);
        assertTrue(validar(datos).isEmpty());
        datos.observaciones = texto(401);
        assertEquals("Debe tener máximo 400 caracteres", validar(datos).get("observaciones"));
    }

    @Test
    public void observaciones_noCuentanLosEspaciosDeLosExtremos() {
        MonitoreoRequest datos = valida();
        datos.observaciones = "  " + texto(400) + "  ";
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void variosErrores_quedanEnElOrdenDelFormulario() {
        MonitoreoRequest datos = valida();
        datos.observaciones = texto(401);
        datos.temperatura = 95.0;
        datos.fechaMonitoreo = "2026-12-31";
        Map<String, String> errores = validar(datos);
        assertEquals(Arrays.asList("fecha_monitoreo", "temperatura", "observaciones"),
                Arrays.asList(errores.keySet().toArray(new String[0])));
    }

    // ------------------------------------------------------------------
    // Rangos recomendados (alertas) y fase finalizada
    // ------------------------------------------------------------------

    @Test
    public void temperaturaAlta_soloPorEncimaDe70() {
        assertFalse(MonitoreoValidador.temperaturaAlta(70.0));
        assertTrue(MonitoreoValidador.temperaturaAlta(70.1));
        assertFalse(MonitoreoValidador.temperaturaAlta(null));
    }

    @Test
    public void humedad_fueraDe40a65_esAlerta() {
        assertFalse(MonitoreoValidador.humedadBaja(40.0));
        assertTrue(MonitoreoValidador.humedadBaja(39.9));
        assertFalse(MonitoreoValidador.humedadAlta(65.0));
        assertTrue(MonitoreoValidador.humedadAlta(65.1));
        assertFalse(MonitoreoValidador.humedadBaja(null));
        assertFalse(MonitoreoValidador.humedadAlta(null));
    }

    @Test
    public void fueraDeRango_pideConfirmacion() {
        MonitoreoRequest datos = valida();
        assertFalse(MonitoreoValidador.fueraDeRango(datos));
        datos.temperatura = 72.0;
        assertTrue(MonitoreoValidador.fueraDeRango(datos));
        datos.temperatura = 55.0;
        datos.humedad = 30.0;
        assertTrue(MonitoreoValidador.fueraDeRango(datos));
        datos.humedad = 70.0;
        assertTrue(MonitoreoValidador.fueraDeRango(datos));
        assertFalse(MonitoreoValidador.fueraDeRango(null));
    }

    @Test
    public void fueraDeRango_noEsUnErrorDeValidacion() {
        MonitoreoRequest datos = valida();
        datos.temperatura = 75.0;
        datos.humedad = 80.0;
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void pilaFinalizada_noAdmiteMediciones() {
        assertFalse(MonitoreoValidador.admiteMediciones("FINALIZADA"));
        assertTrue(MonitoreoValidador.admiteMediciones("TERMOFILICA"));
        assertTrue(MonitoreoValidador.admiteMediciones("MESOFILICA"));
    }
}
