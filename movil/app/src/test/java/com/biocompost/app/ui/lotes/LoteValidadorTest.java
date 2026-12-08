package com.biocompost.app.ui.lotes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.biocompost.app.data.remote.dto.LoteRequest;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;

/**
 * Pruebas de LoteValidador: el caso válido y cada regla de LoteEntrada (backend/schemas/lote.py)
 * y de lotes_service._validar (fecha de inicio de la pila y abono que no supera el residuo).
 */
public class LoteValidadorTest {

    /** "Hoy" fijo para que las pruebas no dependan del día en que se ejecutan. */
    private static final String HOY = "2026-12-07";
    /** Inicio de la pila elegida (como la P-2026-02 de los datos de prueba). */
    private static final String INICIO_PILA = "2026-06-08";

    /** Un lote que cumple todas las reglas. Cada prueba cambia un solo dato. */
    private static LoteRequest loteValido() {
        LoteRequest datos = new LoteRequest();
        datos.idPila = 2;
        datos.codigoLote = "L-2026-005";
        datos.fechaProduccion = "2026-09-18";
        datos.kilosProducidos = 1250.5;
        datos.calidad = "ESTANDAR";
        datos.estado = "DISPONIBLE";
        datos.observaciones = "Empacado en bultos de 40 kg";
        return datos;
    }

    private static Map<String, String> validar(LoteRequest datos) {
        return LoteValidador.validar(datos, HOY, INICIO_PILA);
    }

    /** Texto de n letras "A" (para probar longitudes). */
    private static String letras(int n) {
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < n; i++) {
            texto.append('A');
        }
        return texto.toString();
    }

    // ------------------------------------------------------------------
    // Caso válido
    // ------------------------------------------------------------------

    @Test
    public void loteValido_noTieneErrores() {
        assertTrue(validar(loteValido()).isEmpty());
    }

    @Test
    public void loteValido_conLaReglaDeLaPila_noTieneErrores() {
        // La pila recibió 5.000 kg y ya tiene 3.300 kg en lotes: caben 1.700 kg
        assertTrue(LoteValidador.validar(loteValido(), HOY, INICIO_PILA, 5000.0, 3300.0).isEmpty());
    }

    @Test
    public void datosNull_marcaLosCuatroObligatoriosEnElOrdenDelFormulario() {
        Map<String, String> errores = validar(null);
        assertEquals(Arrays.asList(LoteValidador.CAMPO_PILA, LoteValidador.CAMPO_CODIGO,
                        LoteValidador.CAMPO_FECHA, LoteValidador.CAMPO_KILOS),
                new ArrayList<>(errores.keySet()));
    }

    // ------------------------------------------------------------------
    // Pila (id_pila > 0)
    // ------------------------------------------------------------------

    @Test
    public void pila_obligatoria() {
        LoteRequest datos = loteValido();
        datos.idPila = null;
        assertEquals(LoteValidador.MENSAJE_PILA_OBLIGATORIA, validar(datos).get(LoteValidador.CAMPO_PILA));
    }

    @Test
    public void pila_ceroONegativa_noEsValida() {
        LoteRequest datos = loteValido();
        datos.idPila = 0;
        assertEquals(LoteValidador.MENSAJE_PILA_OBLIGATORIA, validar(datos).get(LoteValidador.CAMPO_PILA));
        datos.idPila = -3;
        assertEquals(LoteValidador.MENSAJE_PILA_OBLIGATORIA, validar(datos).get(LoteValidador.CAMPO_PILA));
    }

    // ------------------------------------------------------------------
    // Código (3 a 20 caracteres, ^[A-Za-z0-9-]+$)
    // ------------------------------------------------------------------

    @Test
    public void codigo_obligatorio() {
        LoteRequest datos = loteValido();
        datos.codigoLote = null;
        assertEquals(LoteValidador.MENSAJE_CODIGO_OBLIGATORIO, validar(datos).get(LoteValidador.CAMPO_CODIGO));
        datos.codigoLote = "   ";
        assertEquals(LoteValidador.MENSAJE_CODIGO_OBLIGATORIO, validar(datos).get(LoteValidador.CAMPO_CODIGO));
    }

    @Test
    public void codigo_muyCorto() {
        LoteRequest datos = loteValido();
        datos.codigoLote = "L1";
        assertEquals(LoteValidador.MENSAJE_CODIGO_CORTO, validar(datos).get(LoteValidador.CAMPO_CODIGO));
    }

    @Test
    public void codigo_muyLargo() {
        LoteRequest datos = loteValido();
        datos.codigoLote = letras(21);
        assertEquals(LoteValidador.MENSAJE_CODIGO_LARGO, validar(datos).get(LoteValidador.CAMPO_CODIGO));
    }

    @Test
    public void codigo_limitesDe3y20_sonValidos() {
        LoteRequest datos = loteValido();
        datos.codigoLote = "L-1";
        assertNull(validar(datos).get(LoteValidador.CAMPO_CODIGO));
        datos.codigoLote = letras(20);
        assertNull(validar(datos).get(LoteValidador.CAMPO_CODIGO));
    }

    @Test
    public void codigo_conEspaciosOSimbolos_noEsValido() {
        LoteRequest datos = loteValido();
        for (String codigo : new String[]{"L 2026 005", "L_2026_005", "L-2026#5", "LOTE-Ñ1"}) {
            datos.codigoLote = codigo;
            assertEquals(codigo, LoteValidador.MENSAJE_CODIGO_FORMATO,
                    validar(datos).get(LoteValidador.CAMPO_CODIGO));
        }
    }

    @Test
    public void codigo_minusculasYEspaciosAlRededor_sonValidos() {
        // El backend quita los espacios de los extremos y lo pasa a mayúsculas
        LoteRequest datos = loteValido();
        datos.codigoLote = "  l-2026-005  ";
        assertNull(validar(datos).get(LoteValidador.CAMPO_CODIGO));
    }

    // ------------------------------------------------------------------
    // Fecha de producción (obligatoria, no futura, no anterior al inicio de la pila)
    // ------------------------------------------------------------------

    @Test
    public void fecha_obligatoria() {
        LoteRequest datos = loteValido();
        datos.fechaProduccion = null;
        assertEquals(LoteValidador.MENSAJE_FECHA_OBLIGATORIA, validar(datos).get(LoteValidador.CAMPO_FECHA));
    }

    @Test
    public void fecha_conFormatoDistinto_noEsValida() {
        LoteRequest datos = loteValido();
        datos.fechaProduccion = "18/09/2026";
        assertEquals(LoteValidador.MENSAJE_FECHA_FORMATO, validar(datos).get(LoteValidador.CAMPO_FECHA));
    }

    @Test
    public void fecha_queNoExiste_noEsValida() {
        LoteRequest datos = loteValido();
        datos.fechaProduccion = "2026-02-30";
        assertEquals(LoteValidador.MENSAJE_FECHA_FORMATO, validar(datos).get(LoteValidador.CAMPO_FECHA));
        datos.fechaProduccion = "2026-13-01";
        assertEquals(LoteValidador.MENSAJE_FECHA_FORMATO, validar(datos).get(LoteValidador.CAMPO_FECHA));
    }

    @Test
    public void fecha_futura_noEsValida() {
        LoteRequest datos = loteValido();
        datos.fechaProduccion = "2026-12-08";
        assertEquals(LoteValidador.MENSAJE_FECHA_FUTURA, validar(datos).get(LoteValidador.CAMPO_FECHA));
    }

    @Test
    public void fecha_deHoy_esValida() {
        LoteRequest datos = loteValido();
        datos.fechaProduccion = HOY;
        assertNull(validar(datos).get(LoteValidador.CAMPO_FECHA));
    }

    @Test
    public void fecha_anteriorAlInicioDeLaPila_noEsValida() {
        LoteRequest datos = loteValido();
        datos.fechaProduccion = "2026-06-07";
        String mensaje = validar(datos).get(LoteValidador.CAMPO_FECHA);
        assertEquals(LoteValidador.MENSAJE_FECHA_ANTES_DE_LA_PILA + " (08/06/2026)", mensaje);
    }

    @Test
    public void fecha_igualAlInicioDeLaPila_esValida() {
        LoteRequest datos = loteValido();
        datos.fechaProduccion = INICIO_PILA;
        assertNull(validar(datos).get(LoteValidador.CAMPO_FECHA));
    }

    @Test
    public void fecha_inicioDeLaPilaConHora_seComparaSoloLaFecha() {
        LoteRequest datos = loteValido();
        datos.fechaProduccion = "2026-06-07";
        Map<String, String> errores = LoteValidador.validar(datos, HOY, "2026-06-08T00:00:00");
        assertTrue(errores.containsKey(LoteValidador.CAMPO_FECHA));
        datos.fechaProduccion = "2026-06-08";
        assertTrue(LoteValidador.validar(datos, HOY, "2026-06-08T00:00:00").isEmpty());
    }

    @Test
    public void fecha_sinPilaElegida_noSeComparaConElInicio() {
        LoteRequest datos = loteValido();
        datos.fechaProduccion = "2020-01-15";
        assertNull(LoteValidador.validar(datos, HOY, null).get(LoteValidador.CAMPO_FECHA));
    }

    // ------------------------------------------------------------------
    // Kilos producidos (mayor que 0 y hasta 100.000)
    // ------------------------------------------------------------------

    @Test
    public void kilos_obligatorios() {
        LoteRequest datos = loteValido();
        datos.kilosProducidos = null;
        assertEquals(LoteValidador.MENSAJE_KILOS_OBLIGATORIOS, validar(datos).get(LoteValidador.CAMPO_KILOS));
    }

    @Test
    public void kilos_queNoSonUnNumero() {
        LoteRequest datos = loteValido();
        datos.kilosProducidos = Double.NaN;
        assertEquals(LoteValidador.MENSAJE_KILOS_NO_NUMERO, validar(datos).get(LoteValidador.CAMPO_KILOS));
    }

    @Test
    public void kilos_ceroONegativos_noSonValidos() {
        LoteRequest datos = loteValido();
        datos.kilosProducidos = 0.0;
        assertEquals(LoteValidador.MENSAJE_KILOS_MAYOR_QUE_CERO, validar(datos).get(LoteValidador.CAMPO_KILOS));
        datos.kilosProducidos = -5.0;
        assertEquals(LoteValidador.MENSAJE_KILOS_MAYOR_QUE_CERO, validar(datos).get(LoteValidador.CAMPO_KILOS));
    }

    @Test
    public void kilos_limites() {
        LoteRequest datos = loteValido();
        datos.kilosProducidos = 0.01;
        assertNull(validar(datos).get(LoteValidador.CAMPO_KILOS));
        datos.kilosProducidos = 100000.0;
        assertNull(validar(datos).get(LoteValidador.CAMPO_KILOS));
        datos.kilosProducidos = 100000.01;
        assertEquals(LoteValidador.MENSAJE_KILOS_MAXIMO, validar(datos).get(LoteValidador.CAMPO_KILOS));
    }

    // ------------------------------------------------------------------
    // Regla de la pila: abono ya registrado + kilos nuevos <= residuo recibido
    // ------------------------------------------------------------------

    @Test
    public void abono_justoLoDisponible_esValido() {
        LoteRequest datos = loteValido();
        datos.kilosProducidos = 1700.0;
        assertTrue(LoteValidador.validar(datos, HOY, INICIO_PILA, 5000.0, 3300.0).isEmpty());
    }

    @Test
    public void abono_queSuperaElResiduoDeLaPila_noEsValido() {
        LoteRequest datos = loteValido();
        datos.kilosProducidos = 1700.5;
        String mensaje = LoteValidador.validar(datos, HOY, INICIO_PILA, 5000.0, 3300.0)
                .get(LoteValidador.CAMPO_KILOS);
        assertEquals("El abono total de la pila (5.000,5 kg) supera el residuo que recibió (5.000 kg)."
                + " Disponible: 1.700 kg", mensaje);
    }

    @Test
    public void abono_pilaSinResiduo_noAdmiteKilos() {
        LoteRequest datos = loteValido();
        datos.kilosProducidos = 1.0;
        assertTrue(LoteValidador.validar(datos, HOY, INICIO_PILA, 0.0, 0.0)
                .containsKey(LoteValidador.CAMPO_KILOS));
    }

    @Test
    public void abono_sinAbonoPrevio_cuentaComoCero() {
        LoteRequest datos = loteValido();
        datos.kilosProducidos = 5000.0;
        assertTrue(LoteValidador.validar(datos, HOY, INICIO_PILA, 5000.0, null).isEmpty());
    }

    @Test
    public void abono_sinDatosDeLaPila_noSeRevisa() {
        LoteRequest datos = loteValido();
        datos.kilosProducidos = 90000.0;
        assertTrue(LoteValidador.validar(datos, HOY, INICIO_PILA, null, null).isEmpty());
        // La versión de tres parámetros tampoco revisa esta regla
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void abono_primeroSeReportaElRangoDeLosKilos() {
        LoteRequest datos = loteValido();
        datos.kilosProducidos = 0.0;
        assertEquals(LoteValidador.MENSAJE_KILOS_MAYOR_QUE_CERO,
                LoteValidador.validar(datos, HOY, INICIO_PILA, 10.0, 10.0).get(LoteValidador.CAMPO_KILOS));
    }

    @Test
    public void kilosConPuntosDeMiles_seDetectan() {
        // "1.700" se leería como 1,7 kg: el formulario pide escribirlo sin puntos
        assertTrue(LoteValidador.pareceConPuntosDeMiles("1.700"));
        assertTrue(LoteValidador.pareceConPuntosDeMiles("12.500"));
        assertTrue(LoteValidador.pareceConPuntosDeMiles(" 100.000 "));
        assertTrue(LoteValidador.pareceConPuntosDeMiles("1.250.000"));
        // Aquí el punto (o la coma) sí es decimal, o no hay separador
        assertFalse(LoteValidador.pareceConPuntosDeMiles("1700"));
        assertFalse(LoteValidador.pareceConPuntosDeMiles("1.5"));
        assertFalse(LoteValidador.pareceConPuntosDeMiles("1250.75"));
        assertFalse(LoteValidador.pareceConPuntosDeMiles("0.500"));
        assertFalse(LoteValidador.pareceConPuntosDeMiles("1,700"));
        assertFalse(LoteValidador.pareceConPuntosDeMiles(null));
        assertFalse(LoteValidador.pareceConPuntosDeMiles("  "));
    }

    @Test
    public void kgDisponibles_restaYNuncaEsNegativo() {
        assertEquals(1700.0, LoteValidador.kgDisponibles(5000.0, 3300.0), 0.0001);
        assertEquals(0.0, LoteValidador.kgDisponibles(null, null), 0.0001);
        assertEquals(800.0, LoteValidador.kgDisponibles(800.0, null), 0.0001);
        assertEquals(0.0, LoteValidador.kgDisponibles(1000.0, 1500.0), 0.0001);
    }

    // ------------------------------------------------------------------
    // Calidad y estado (opcionales; si llegan, deben ser valores permitidos)
    // ------------------------------------------------------------------

    @Test
    public void calidad_valoresPermitidos() {
        LoteRequest datos = loteValido();
        for (String calidad : LoteValidador.CALIDADES) {
            datos.calidad = calidad;
            assertNull(calidad, validar(datos).get(LoteValidador.CAMPO_CALIDAD));
        }
        datos.calidad = null; // la API usa ESTANDAR
        assertNull(validar(datos).get(LoteValidador.CAMPO_CALIDAD));
    }

    @Test
    public void calidad_noPermitida() {
        LoteRequest datos = loteValido();
        datos.calidad = "BUENA";
        assertEquals(LoteValidador.MENSAJE_CALIDAD, validar(datos).get(LoteValidador.CAMPO_CALIDAD));
        datos.calidad = "premium"; // el backend distingue mayúsculas
        assertEquals(LoteValidador.MENSAJE_CALIDAD, validar(datos).get(LoteValidador.CAMPO_CALIDAD));
    }

    @Test
    public void estado_valoresPermitidos() {
        LoteRequest datos = loteValido();
        for (String estado : LoteValidador.ESTADOS) {
            datos.estado = estado;
            assertNull(estado, validar(datos).get(LoteValidador.CAMPO_ESTADO));
        }
        datos.estado = null; // la API usa DISPONIBLE
        assertNull(validar(datos).get(LoteValidador.CAMPO_ESTADO));
    }

    @Test
    public void estado_noPermitido() {
        LoteRequest datos = loteValido();
        datos.estado = "VENDIDO";
        assertEquals(LoteValidador.MENSAJE_ESTADO, validar(datos).get(LoteValidador.CAMPO_ESTADO));
    }

    @Test
    public void valoresPorDefecto_sonPermitidos() {
        assertTrue(LoteValidador.CALIDADES.contains(LoteValidador.CALIDAD_POR_DEFECTO));
        assertTrue(LoteValidador.ESTADOS.contains(LoteValidador.ESTADO_POR_DEFECTO));
    }

    // ------------------------------------------------------------------
    // Observaciones (opcionales, máximo 400 caracteres)
    // ------------------------------------------------------------------

    @Test
    public void observaciones_opcionales() {
        LoteRequest datos = loteValido();
        datos.observaciones = null;
        assertTrue(validar(datos).isEmpty());
        datos.observaciones = "   ";
        assertTrue(validar(datos).isEmpty());
    }

    @Test
    public void observaciones_maximo400() {
        LoteRequest datos = loteValido();
        datos.observaciones = letras(400);
        assertNull(validar(datos).get(LoteValidador.CAMPO_OBSERVACIONES));
        datos.observaciones = letras(401);
        assertEquals(LoteValidador.MENSAJE_OBSERVACIONES_LARGAS,
                validar(datos).get(LoteValidador.CAMPO_OBSERVACIONES));
    }

    // ------------------------------------------------------------------
    // Fases de pila que pueden producir un lote
    // ------------------------------------------------------------------

    @Test
    public void pilaPuedeProducirLote_soloEnMaduracionOFinalizada() {
        assertTrue(LoteValidador.pilaPuedeProducirLote("MADURACION"));
        assertTrue(LoteValidador.pilaPuedeProducirLote("FINALIZADA"));
        assertFalse(LoteValidador.pilaPuedeProducirLote("MESOFILICA"));
        assertFalse(LoteValidador.pilaPuedeProducirLote("TERMOFILICA"));
        assertFalse(LoteValidador.pilaPuedeProducirLote("ENFRIAMIENTO"));
        assertFalse(LoteValidador.pilaPuedeProducirLote(null));
    }
}
