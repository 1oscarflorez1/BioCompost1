package com.biocompost.app.ui.recolecciones;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.biocompost.app.data.remote.dto.RecoleccionRequest;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;

/**
 * Pruebas de RecoleccionValidador: las mismas reglas de RecoleccionEntrada en el backend
 * (backend/schemas/recoleccion.py). Cada prueba parte de una recolección válida y cambia un dato.
 */
public class RecoleccionValidadorTest {

    /** "Hoy" fijo, para que las pruebas no dependan de la fecha del computador. */
    private static final String HOY = "2026-12-07";

    /** Recolección válida: APTO, sin pila y sin observaciones. */
    private static RecoleccionRequest valida() {
        RecoleccionRequest datos = new RecoleccionRequest();
        datos.idProveedor = 3;
        datos.idPila = null;
        datos.fechaRecoleccion = "2026-12-01";
        datos.pesoKg = 320.5;
        datos.tipoResiduo = "FRUTAS";
        datos.clasificacion = RecoleccionValidador.APTO;
        datos.observaciones = null;
        return datos;
    }

    private static Map<String, String> validar(RecoleccionRequest datos) {
        return RecoleccionValidador.validar(datos, HOY);
    }

    /** Texto de "largo" caracteres (sin String.repeat, que no existe en todas las versiones). */
    private static String texto(int largo) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < largo; i++) {
            sb.append('a');
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // Casos válidos
    // ------------------------------------------------------------------

    @Test
    public void valida_aptoSinPilaNiObservaciones_noTieneErrores() {
        assertTrue(validar(valida()).isEmpty());
    }

    @Test
    public void valida_condicionadoConMotivoYPila_noTieneErrores() {
        RecoleccionRequest datos = valida();
        datos.clasificacion = RecoleccionValidador.CONDICIONADO;
        datos.observaciones = "Traía algo de plástico";
        datos.idPila = 2;
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void valida_rechazadoConMotivoYSinPila_noTieneErrores() {
        RecoleccionRequest datos = valida();
        datos.clasificacion = RecoleccionValidador.RECHAZADO;
        datos.observaciones = "Residuo contaminado";
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void valida_fechaDeHoy_noEsFutura() {
        RecoleccionRequest datos = valida();
        datos.fechaRecoleccion = HOY;
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void valida_pesoEnLosLimites() {
        RecoleccionRequest datos = valida();
        datos.pesoKg = 50000.0;
        assertTrue(validar(datos).isEmpty());
        datos.pesoKg = 0.01;
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void valida_clasificacionNull_elBackendUsaApto() {
        RecoleccionRequest datos = valida();
        datos.clasificacion = null; // Gson no la envía y el backend toma APTO
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void valida_todosLosTiposDeResiduoDelCatalogo() {
        for (String tipo : RecoleccionValidador.TIPOS_RESIDUO) {
            RecoleccionRequest datos = valida();
            datos.tipoResiduo = tipo;
            assertTrue("Debe aceptar " + tipo, validar(datos).isEmpty());
        }
    }

    // ------------------------------------------------------------------
    // Proveedor
    // ------------------------------------------------------------------

    @Test
    public void proveedor_obligatorio() {
        RecoleccionRequest datos = valida();
        datos.idProveedor = null;
        assertEquals(RecoleccionValidador.ERROR_PROVEEDOR, validar(datos).get("id_proveedor"));
    }

    @Test
    public void proveedor_debeSerMayorQueCero() {
        RecoleccionRequest datos = valida();
        datos.idProveedor = 0;
        assertEquals(RecoleccionValidador.ERROR_PROVEEDOR, validar(datos).get("id_proveedor"));
    }

    // ------------------------------------------------------------------
    // Fecha
    // ------------------------------------------------------------------

    @Test
    public void fecha_obligatoria() {
        RecoleccionRequest datos = valida();
        datos.fechaRecoleccion = null;
        assertEquals(RecoleccionValidador.ERROR_FECHA_OBLIGATORIA, validar(datos).get("fecha_recoleccion"));
        datos.fechaRecoleccion = "   ";
        assertEquals(RecoleccionValidador.ERROR_FECHA_OBLIGATORIA, validar(datos).get("fecha_recoleccion"));
    }

    @Test
    public void fecha_conFormatoDePantalla_noEsValida() {
        RecoleccionRequest datos = valida();
        datos.fechaRecoleccion = "01/12/2026"; // la API espera "yyyy-MM-dd"
        assertEquals(RecoleccionValidador.ERROR_FECHA_FORMATO, validar(datos).get("fecha_recoleccion"));
    }

    @Test
    public void fecha_queNoExisteEnElCalendario_noEsValida() {
        RecoleccionRequest datos = valida();
        datos.fechaRecoleccion = "2026-02-30"; // febrero no tiene 30 días
        assertEquals(RecoleccionValidador.ERROR_FECHA_FORMATO, validar(datos).get("fecha_recoleccion"));
        datos.fechaRecoleccion = "2026-13-01"; // no existe el mes 13
        assertEquals(RecoleccionValidador.ERROR_FECHA_FORMATO, validar(datos).get("fecha_recoleccion"));
        datos.fechaRecoleccion = "2026-1-5"; // faltan los ceros: debe ser 2026-01-05
        assertEquals(RecoleccionValidador.ERROR_FECHA_FORMATO, validar(datos).get("fecha_recoleccion"));
    }

    @Test
    public void fecha_29DeFebreroDeAnioBisiesto_esValida() {
        RecoleccionRequest datos = valida();
        datos.fechaRecoleccion = "2024-02-29";
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void fecha_futura_noSePermite() {
        RecoleccionRequest datos = valida();
        datos.fechaRecoleccion = "2026-12-08";
        assertEquals(RecoleccionValidador.ERROR_FECHA_FUTURA, validar(datos).get("fecha_recoleccion"));
        datos.fechaRecoleccion = "2027-01-01";
        assertEquals(RecoleccionValidador.ERROR_FECHA_FUTURA, validar(datos).get("fecha_recoleccion"));
    }

    @Test
    public void fecha_seComparaComoTexto_tambienAlCambiarDeAnio() {
        RecoleccionRequest datos = valida();
        datos.fechaRecoleccion = "2026-12-31";
        assertTrue(RecoleccionValidador.validar(datos, "2027-01-01").isEmpty());
    }

    @Test
    public void fecha_sinHoy_noRevisaLaFechaFutura() {
        RecoleccionRequest datos = valida();
        datos.fechaRecoleccion = "2030-01-01";
        assertTrue(RecoleccionValidador.validar(datos, null).isEmpty());
    }

    // ------------------------------------------------------------------
    // Peso
    // ------------------------------------------------------------------

    @Test
    public void peso_obligatorio() {
        RecoleccionRequest datos = valida();
        datos.pesoKg = null;
        assertEquals(RecoleccionValidador.ERROR_PESO_OBLIGATORIO, validar(datos).get("peso_kg"));
    }

    @Test
    public void peso_ceroONegativo_noSePermite() {
        RecoleccionRequest datos = valida();
        datos.pesoKg = 0.0;
        assertEquals(RecoleccionValidador.ERROR_PESO_MINIMO, validar(datos).get("peso_kg"));
        datos.pesoKg = -5.0;
        assertEquals(RecoleccionValidador.ERROR_PESO_MINIMO, validar(datos).get("peso_kg"));
    }

    @Test
    public void peso_mayorQue50000_noSePermite() {
        RecoleccionRequest datos = valida();
        datos.pesoKg = 50000.01;
        assertEquals(RecoleccionValidador.ERROR_PESO_MAXIMO, validar(datos).get("peso_kg"));
    }

    @Test
    public void peso_queNoEsUnNumero_noSePermite() {
        RecoleccionRequest datos = valida();
        datos.pesoKg = Double.NaN;
        assertEquals(RecoleccionValidador.ERROR_PESO_NO_NUMERO, validar(datos).get("peso_kg"));
        datos.pesoKg = Double.POSITIVE_INFINITY;
        assertEquals(RecoleccionValidador.ERROR_PESO_NO_NUMERO, validar(datos).get("peso_kg"));
    }

    // ------------------------------------------------------------------
    // Tipo de residuo
    // ------------------------------------------------------------------

    @Test
    public void tipoResiduo_obligatorio() {
        RecoleccionRequest datos = valida();
        datos.tipoResiduo = null;
        assertEquals(RecoleccionValidador.ERROR_TIPO_OBLIGATORIO, validar(datos).get("tipo_residuo"));
        datos.tipoResiduo = "";
        assertEquals(RecoleccionValidador.ERROR_TIPO_OBLIGATORIO, validar(datos).get("tipo_residuo"));
    }

    @Test
    public void tipoResiduo_fueraDelCatalogo_noSePermite() {
        RecoleccionRequest datos = valida();
        datos.tipoResiduo = "PLASTICO";
        assertEquals(RecoleccionValidador.ERROR_TIPO_NO_PERMITIDO, validar(datos).get("tipo_residuo"));
        datos.tipoResiduo = "frutas"; // el código va en mayúsculas, como en la base de datos
        assertEquals(RecoleccionValidador.ERROR_TIPO_NO_PERMITIDO, validar(datos).get("tipo_residuo"));
    }

    // ------------------------------------------------------------------
    // Clasificación
    // ------------------------------------------------------------------

    @Test
    public void clasificacion_fueraDelCatalogo_noSePermite() {
        RecoleccionRequest datos = valida();
        datos.clasificacion = "BUENO";
        Map<String, String> errores = validar(datos);
        assertEquals(RecoleccionValidador.ERROR_CLASIFICACION_NO_PERMITIDA, errores.get("clasificacion"));
        // Con una clasificación inválida no se exige el motivo (como en el backend)
        assertFalse(errores.containsKey("observaciones"));
    }

    // ------------------------------------------------------------------
    // Pila
    // ------------------------------------------------------------------

    @Test
    public void pila_debeSerMayorQueCero() {
        RecoleccionRequest datos = valida();
        datos.idPila = 0;
        assertEquals(RecoleccionValidador.ERROR_PILA_NO_VALIDA, validar(datos).get("id_pila"));
    }

    @Test
    public void pila_conResiduoRechazado_noSePermite() {
        RecoleccionRequest datos = valida();
        datos.clasificacion = RecoleccionValidador.RECHAZADO;
        datos.observaciones = "Residuo contaminado";
        datos.idPila = 4;
        Map<String, String> errores = validar(datos);
        assertEquals(1, errores.size());
        assertEquals(RecoleccionValidador.ERROR_PILA_RECHAZADO, errores.get("id_pila"));
    }

    @Test
    public void pila_conResiduoApto_esOpcional() {
        RecoleccionRequest datos = valida();
        datos.idPila = 4;
        assertTrue(validar(datos).isEmpty());
    }

    // ------------------------------------------------------------------
    // Observaciones
    // ------------------------------------------------------------------

    @Test
    public void observaciones_masDe400Caracteres_noSePermite() {
        RecoleccionRequest datos = valida();
        datos.observaciones = texto(401);
        assertEquals(RecoleccionValidador.ERROR_OBSERVACIONES_LARGAS, validar(datos).get("observaciones"));
    }

    @Test
    public void observaciones_400Caracteres_siSePermite() {
        RecoleccionRequest datos = valida();
        datos.observaciones = texto(400);
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void observaciones_losEspaciosDeLosExtremos_noCuentan() {
        RecoleccionRequest datos = valida();
        datos.observaciones = "  " + texto(400) + "  "; // el backend también los quita
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void observaciones_obligatoriasSiEsCondicionado() {
        RecoleccionRequest datos = valida();
        datos.clasificacion = RecoleccionValidador.CONDICIONADO;
        assertEquals(RecoleccionValidador.ERROR_MOTIVO_OBLIGATORIO, validar(datos).get("observaciones"));
    }

    @Test
    public void observaciones_obligatoriasSiEsRechazado() {
        RecoleccionRequest datos = valida();
        datos.clasificacion = RecoleccionValidador.RECHAZADO;
        assertEquals(RecoleccionValidador.ERROR_MOTIVO_OBLIGATORIO, validar(datos).get("observaciones"));
    }

    @Test
    public void observaciones_soloEspacios_cuentanComoVacias() {
        RecoleccionRequest datos = valida();
        datos.clasificacion = RecoleccionValidador.CONDICIONADO;
        datos.observaciones = "    ";
        assertEquals(RecoleccionValidador.ERROR_MOTIVO_OBLIGATORIO, validar(datos).get("observaciones"));
    }

    // ------------------------------------------------------------------
    // Varios errores a la vez
    // ------------------------------------------------------------------

    @Test
    public void variosErrores_enElOrdenDelFormulario() {
        RecoleccionRequest datos = new RecoleccionRequest();
        datos.clasificacion = RecoleccionValidador.CONDICIONADO;
        Map<String, String> errores = validar(datos);
        assertEquals(Arrays.asList("id_proveedor", "fecha_recoleccion", "peso_kg", "tipo_residuo", "observaciones"),
                new ArrayList<>(errores.keySet()));
    }

    @Test
    public void sinDatos_reportaLosCamposObligatorios() {
        Map<String, String> errores = RecoleccionValidador.validar(null, HOY);
        assertEquals(Arrays.asList("id_proveedor", "fecha_recoleccion", "peso_kg", "tipo_residuo"),
                new ArrayList<>(errores.keySet()));
    }
}
