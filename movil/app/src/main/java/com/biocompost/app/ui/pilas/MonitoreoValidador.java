package com.biocompost.app.ui.pilas;

import com.biocompost.app.data.remote.dto.MonitoreoRequest;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Validación local del formulario de monitoreo, con las MISMAS reglas del backend:
 * backend/schemas/monitoreo.py (MonitoreoEntrada) y backend/services/monitoreos_service.py.
 * Así el usuario ve el error en el campo sin esperar la respuesta del servidor.
 *
 * También reúne los rangos RECOMENDADOS del compostaje (backend/models/catalogos.py): una medición
 * fuera de ellos no es un error, se guarda con alerta (temperatura > 70 °C o humedad fuera de 40-65 %).
 *
 * Es Java puro (sin clases de Android ni R): se prueba con JUnit en MonitoreoValidadorTest.
 */
public final class MonitoreoValidador {

    // ----- Rangos válidos (si no se cumplen, el backend responde 422) -----
    public static final int TEMPERATURA_MINIMA = 0;
    public static final int TEMPERATURA_MAXIMA = 90;
    public static final int HUMEDAD_MINIMA = 0;
    public static final int HUMEDAD_MAXIMA = 100;
    public static final int PH_MINIMO = 0;
    public static final int PH_MAXIMO = 14;
    public static final int OBSERVACIONES_MAXIMO = 400;

    // ----- Rangos recomendados (fuera de ellos la medición queda con alerta) -----
    public static final int TEMPERATURA_RECOMENDADA_MAXIMA = 70;
    public static final int HUMEDAD_RECOMENDADA_MINIMA = 40;
    public static final int HUMEDAD_RECOMENDADA_MAXIMA = 65;

    /** Fase en la que la pila ya no recibe mediciones (el backend responde 400). */
    public static final String FASE_FINALIZADA = "FINALIZADA";

    // ----- Mensajes: los mismos textos que traduce el backend (core/errores.py) -----
    static final String CAMPO_OBLIGATORIO = "Campo obligatorio";
    static final String MAYOR_QUE_CERO = "Debe ser mayor que 0";
    static final String FECHA_NO_VALIDA = "Fecha no válida (use el formato AAAA-MM-DD)";
    static final String FECHA_FUTURA = "La fecha no puede ser posterior a hoy";
    static final String FECHA_ANTES_DEL_INICIO = "La fecha del monitoreo es anterior a la fecha de inicio de la pila";
    static final String VOLTEO_NO_VALIDO = "Valor no permitido. Opciones: 'S' o 'N'";
    static final String OBSERVACIONES_LARGAS = "Debe tener máximo " + OBSERVACIONES_MAXIMO + " caracteres";

    private MonitoreoValidador() {
        // Solo métodos estáticos
    }

    /**
     * Revisa los datos antes de enviarlos a POST api/monitoreos.
     *
     * @param datos           lo que escribió el usuario (los campos vacíos llegan en null)
     * @param hoyIso          la fecha de hoy "yyyy-MM-dd" (en la app, Formatos.hoyIso())
     * @param fechaInicioPila fecha de inicio de la pila "yyyy-MM-dd"; null si no se conoce
     * @return campo de la API (snake_case) -> mensaje en español; vacío si todo está bien.
     *         Es un LinkedHashMap: los errores quedan en el orden del formulario.
     */
    public static Map<String, String> validar(MonitoreoRequest datos, String hoyIso, String fechaInicioPila) {
        Map<String, String> errores = new LinkedHashMap<>();
        if (datos == null) {
            datos = new MonitoreoRequest(); // sin datos: se reportan los campos obligatorios
        }

        // id_pila: obligatorio y mayor que 0
        if (datos.idPila == null) {
            errores.put("id_pila", CAMPO_OBLIGATORIO);
        } else if (datos.idPila <= 0) {
            errores.put("id_pila", MAYOR_QUE_CERO);
        }

        // fecha_monitoreo: obligatoria, fecha real, no futura y no anterior al inicio de la pila.
        // Las fechas "yyyy-MM-dd" se comparan como texto: "2026-10-05" va antes que "2026-11-01".
        // La fecha de la medición debe venir exacta ("yyyy-MM-dd"); a la de hoy y a la de inicio de la
        // pila solo se les toman los 10 primeros caracteres por si la API las envía con hora.
        String fecha = datos.fechaMonitoreo;
        String hoy = soloFecha(hoyIso);
        String inicio = soloFecha(fechaInicioPila);
        if (fecha == null || fecha.trim().isEmpty()) {
            errores.put("fecha_monitoreo", CAMPO_OBLIGATORIO);
        } else if (!esFechaValida(fecha)) {
            errores.put("fecha_monitoreo", FECHA_NO_VALIDA);
        } else if (hoy != null && fecha.compareTo(hoy) > 0) {
            errores.put("fecha_monitoreo", FECHA_FUTURA);
        } else if (inicio != null && fecha.compareTo(inicio) < 0) {
            errores.put("fecha_monitoreo", FECHA_ANTES_DEL_INICIO);
        }

        // Números: temperatura y humedad obligatorias; pH opcional. Los límites están incluidos.
        validarRango(errores, "temperatura", datos.temperatura, TEMPERATURA_MINIMA, TEMPERATURA_MAXIMA, true);
        validarRango(errores, "humedad", datos.humedad, HUMEDAD_MINIMA, HUMEDAD_MAXIMA, true);
        validarRango(errores, "ph", datos.ph, PH_MINIMO, PH_MAXIMO, false);

        // volteo: opcional (si no se envía, el backend usa "N"), pero si llega debe ser exactamente "S" o "N"
        if (datos.volteo != null && !"S".equals(datos.volteo) && !"N".equals(datos.volteo)) {
            errores.put("volteo", VOLTEO_NO_VALIDO);
        }

        // observaciones: opcional, máximo 400 caracteres (el backend quita los espacios de los extremos)
        if (datos.observaciones != null && datos.observaciones.trim().length() > OBSERVACIONES_MAXIMO) {
            errores.put("observaciones", OBSERVACIONES_LARGAS);
        }
        return errores;
    }

    // ------------------------------------------------------------------
    // Rangos recomendados (alertas): los usan el formulario y la lista de mediciones
    // ------------------------------------------------------------------

    /** true si la temperatura supera los 70 °C recomendados. */
    public static boolean temperaturaAlta(Double temperatura) {
        return temperatura != null && temperatura > TEMPERATURA_RECOMENDADA_MAXIMA;
    }

    /** true si la humedad está por debajo del 40 % recomendado. */
    public static boolean humedadBaja(Double humedad) {
        return humedad != null && humedad < HUMEDAD_RECOMENDADA_MINIMA;
    }

    /** true si la humedad supera el 65 % recomendado. */
    public static boolean humedadAlta(Double humedad) {
        return humedad != null && humedad > HUMEDAD_RECOMENDADA_MAXIMA;
    }

    /** true si la medición quedará con alerta: el formulario pide confirmación antes de guardarla. */
    public static boolean fueraDeRango(MonitoreoRequest datos) {
        return datos != null
                && (temperaturaAlta(datos.temperatura) || humedadBaja(datos.humedad) || humedadAlta(datos.humedad));
    }

    /** Una pila FINALIZADA ya no admite mediciones (se oculta "Registrar medición" y se bloquea Guardar). */
    public static boolean admiteMediciones(String fase) {
        return !FASE_FINALIZADA.equals(fase);
    }

    // ------------------------------------------------------------------
    // Ayudas privadas
    // ------------------------------------------------------------------

    /**
     * Revisa que un número esté entre minimo y maximo (ambos incluidos), con los mensajes del backend.
     * Si es obligatorio y llega null, el error es "Campo obligatorio".
     */
    private static void validarRango(Map<String, String> errores, String campo, Double valor,
                                     int minimo, int maximo, boolean obligatorio) {
        if (valor == null) {
            if (obligatorio) {
                errores.put(campo, CAMPO_OBLIGATORIO);
            }
            return;
        }
        if (valor < minimo) {
            errores.put(campo, "Debe ser mayor o igual a " + minimo);
        } else if (valor > maximo) {
            errores.put(campo, "Debe ser menor o igual a " + maximo);
        }
    }

    /** Los 10 primeros caracteres de una fecha ("2026-10-05T08:00:00" -> "2026-10-05"); null si está vacía. */
    private static String soloFecha(String texto) {
        if (texto == null || texto.trim().isEmpty()) {
            return null;
        }
        String limpio = texto.trim();
        return limpio.length() > 10 ? limpio.substring(0, 10) : limpio;
    }

    /** true si es una fecha "yyyy-MM-dd" que existe (rechaza "2026-02-30" o "05/10/2026"). */
    private static boolean esFechaValida(String fecha) {
        if (!fecha.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return false;
        }
        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        formato.setLenient(false); // sin esto, "2026-02-30" se convertiría en el 2 de marzo
        // UTC no tiene cambios de horario: ninguna medianoche "deja de existir" en un cambio de hora
        formato.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            formato.parse(fecha);
            return true;
        } catch (ParseException e) {
            return false;
        }
    }
}
