package com.biocompost.app.ui.lotes;

import com.biocompost.app.data.remote.dto.LoteRequest;
import com.biocompost.app.util.Formatos;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Pattern;

/**
 * Valida en el celular el formulario "Nuevo lote" con las MISMAS reglas del backend:
 *   - backend/schemas/lote.py (LoteEntrada): campos obligatorios, longitudes, patrón y rangos.
 *   - backend/services/lotes_service.py (_validar): la fecha no puede ser anterior al inicio de la
 *     pila y el abono total de la pila no puede superar el residuo que recibió.
 *
 * Es Java puro (sin clases de Android ni R), por eso se prueba con JUnit en LoteValidadorTest.
 * Devuelve un mapa "campo de la API -> mensaje" (en el orden del formulario); si está vacío, los
 * datos se pueden enviar. El backend vuelve a validar todo: esto solo evita enviar datos que de
 * seguro serían rechazados y muestra el error junto al campo.
 */
public final class LoteValidador {

    // ----- Nombres de los campos en la API (los mismos que trae un error 422) -----
    public static final String CAMPO_PILA = "id_pila";
    public static final String CAMPO_CODIGO = "codigo_lote";
    public static final String CAMPO_FECHA = "fecha_produccion";
    public static final String CAMPO_KILOS = "kilos_producidos";
    public static final String CAMPO_CALIDAD = "calidad";
    public static final String CAMPO_ESTADO = "estado";
    public static final String CAMPO_OBSERVACIONES = "observaciones";

    // ----- Valores permitidos (backend/models/catalogos.py) -----
    public static final List<String> CALIDADES =
            Collections.unmodifiableList(Arrays.asList("PREMIUM", "ESTANDAR", "REPROCESO"));
    public static final List<String> ESTADOS =
            Collections.unmodifiableList(Arrays.asList("DISPONIBLE", "DESPACHADO"));
    /** Valores por defecto de LoteEntrada cuando no se envían. */
    public static final String CALIDAD_POR_DEFECTO = "ESTANDAR";
    public static final String ESTADO_POR_DEFECTO = "DISPONIBLE";
    /** Solo una pila en estas fases puede producir un lote (si no, el backend responde 400). */
    public static final List<String> FASES_CON_ABONO =
            Collections.unmodifiableList(Arrays.asList("MADURACION", "FINALIZADA"));

    // ----- Límites del esquema LoteEntrada -----
    static final int CODIGO_MIN = 3;
    static final int CODIGO_MAX = 20;
    static final double KILOS_MAX = 100_000;
    static final int OBSERVACIONES_MAX = 400;

    /** Letras, números y guiones: el mismo pattern=r"^[A-Za-z0-9-]+$" del backend. */
    private static final Pattern PATRON_CODIGO = Pattern.compile("^[A-Za-z0-9-]+$");
    /** Fecha como la espera la API: "yyyy-MM-dd". */
    private static final Pattern PATRON_FECHA = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    /** Número escrito con puntos de miles: "1.700", "12.500", "100.000" (no empieza por 0). */
    private static final Pattern PATRON_PUNTOS_DE_MILES = Pattern.compile("^[1-9]\\d{0,2}(\\.\\d{3})+$");

    // ----- Mensajes (las pruebas los comparan) -----
    static final String MENSAJE_PILA_OBLIGATORIA = "Elige la pila de origen";
    static final String MENSAJE_CODIGO_OBLIGATORIO = "Escribe el código del lote";
    static final String MENSAJE_CODIGO_CORTO = "Debe tener al menos 3 caracteres";
    static final String MENSAJE_CODIGO_LARGO = "Debe tener máximo 20 caracteres";
    static final String MENSAJE_CODIGO_FORMATO = "Usa solo letras, números y guiones (sin espacios)";
    static final String MENSAJE_FECHA_OBLIGATORIA = "Elige la fecha de producción";
    static final String MENSAJE_FECHA_FORMATO = "Fecha no válida (use el formato AAAA-MM-DD)";
    static final String MENSAJE_FECHA_FUTURA = "La fecha no puede ser posterior a hoy";
    static final String MENSAJE_FECHA_ANTES_DE_LA_PILA = "La fecha de producción es anterior al inicio de la pila";
    static final String MENSAJE_KILOS_OBLIGATORIOS = "Escribe los kilos producidos";
    static final String MENSAJE_KILOS_NO_NUMERO = "Debe ser un número";
    static final String MENSAJE_KILOS_MAYOR_QUE_CERO = "Debe ser mayor que 0";
    static final String MENSAJE_KILOS_MAXIMO = "Debe ser máximo 100.000 kg";
    static final String MENSAJE_CALIDAD = "Calidad no válida. Opciones: Premium, Estándar o Reproceso";
    static final String MENSAJE_ESTADO = "Estado no válido. Opciones: Disponible o Despachado";
    static final String MENSAJE_OBSERVACIONES_LARGAS = "Debe tener máximo 400 caracteres";

    private LoteValidador() {
        // Solo métodos estáticos
    }

    /**
     * Valida los datos del lote (sin la regla de los kilos disponibles de la pila).
     *
     * @param datos           lo que se va a enviar en POST api/lotes
     * @param hoyIso          la fecha de hoy "yyyy-MM-dd" (en la app, Formatos.hoyIso())
     * @param fechaInicioPila fecha de inicio de la pila elegida, o null si todavía no hay pila
     * @return mapa campo -> mensaje (LinkedHashMap, en el orden del formulario); vacío si todo está bien
     */
    public static Map<String, String> validar(LoteRequest datos, String hoyIso, String fechaInicioPila) {
        return validar(datos, hoyIso, fechaInicioPila, null, null);
    }

    /**
     * Igual que validar(datos, hoyIso, fechaInicioPila) y además revisa la regla de
     * lotes_service._validar: lo ya registrado en lotes de esa pila + los kilos nuevos no puede
     * superar el residuo que recibió la pila.
     *
     * @param kgRecibidosPila residuo que recibió la pila (PilaDto.kgRecibidos); null = no se revisa la regla
     * @param kgAbonoPila     abono ya registrado en lotes de esa pila (PilaDto.kgAbono); null cuenta como 0
     */
    public static Map<String, String> validar(LoteRequest datos, String hoyIso, String fechaInicioPila,
                                              Double kgRecibidosPila, Double kgAbonoPila) {
        Map<String, String> errores = new LinkedHashMap<>();
        LoteRequest lote = datos != null ? datos : new LoteRequest();

        // 1. Pila de origen: obligatoria (id_pila > 0)
        if (lote.idPila == null || lote.idPila <= 0) {
            errores.put(CAMPO_PILA, MENSAJE_PILA_OBLIGATORIA);
        }

        // 2. Código del lote: 3 a 20 caracteres, solo letras, números y guiones
        String codigo = limpiar(lote.codigoLote);
        if (codigo == null) {
            errores.put(CAMPO_CODIGO, MENSAJE_CODIGO_OBLIGATORIO);
        } else if (codigo.length() < CODIGO_MIN) {
            errores.put(CAMPO_CODIGO, MENSAJE_CODIGO_CORTO);
        } else if (codigo.length() > CODIGO_MAX) {
            errores.put(CAMPO_CODIGO, MENSAJE_CODIGO_LARGO);
        } else if (!PATRON_CODIGO.matcher(codigo).matches()) {
            errores.put(CAMPO_CODIGO, MENSAJE_CODIGO_FORMATO);
        }

        // 3. Fecha de producción: obligatoria, no futura y no anterior al inicio de la pila.
        //    Las fechas "yyyy-MM-dd" se comparan como texto: "2026-06-08" va antes que "2026-09-18".
        String fecha = limpiar(lote.fechaProduccion);
        String inicioPila = soloFecha(fechaInicioPila);
        if (fecha == null) {
            errores.put(CAMPO_FECHA, MENSAJE_FECHA_OBLIGATORIA);
        } else if (!PATRON_FECHA.matcher(fecha).matches() || !esFechaReal(fecha)) {
            errores.put(CAMPO_FECHA, MENSAJE_FECHA_FORMATO);
        } else if (hoyIso != null && fecha.compareTo(hoyIso) > 0) {
            errores.put(CAMPO_FECHA, MENSAJE_FECHA_FUTURA);
        } else if (inicioPila != null && fecha.compareTo(inicioPila) < 0) {
            errores.put(CAMPO_FECHA, MENSAJE_FECHA_ANTES_DE_LA_PILA + " (" + Formatos.fecha(inicioPila) + ")");
        }

        // 4. Kilos producidos: mayor que 0 y hasta 100.000; además, sin superar el residuo de la pila
        Double kilos = lote.kilosProducidos;
        if (kilos == null) {
            errores.put(CAMPO_KILOS, MENSAJE_KILOS_OBLIGATORIOS);
        } else if (kilos.isNaN() || kilos.isInfinite()) {
            errores.put(CAMPO_KILOS, MENSAJE_KILOS_NO_NUMERO);
        } else if (kilos <= 0) {
            errores.put(CAMPO_KILOS, MENSAJE_KILOS_MAYOR_QUE_CERO);
        } else if (kilos > KILOS_MAX) {
            errores.put(CAMPO_KILOS, MENSAJE_KILOS_MAXIMO);
        } else if (kgRecibidosPila != null) {
            double abonoYaRegistrado = kgAbonoPila != null ? kgAbonoPila : 0;
            double abonoTotal = abonoYaRegistrado + kilos;
            // Misma comparación del backend: otros_lotes + kilos_producidos > kg_recibidos
            if (abonoTotal > kgRecibidosPila) {
                errores.put(CAMPO_KILOS, "El abono total de la pila (" + Formatos.kg(abonoTotal)
                        + ") supera el residuo que recibió (" + Formatos.kg(kgRecibidosPila)
                        + "). Disponible: " + Formatos.kg(kgDisponibles(kgRecibidosPila, kgAbonoPila)));
            }
        }

        // 5. Calidad y estado: si no se envían, la API usa ESTANDAR y DISPONIBLE; si se envían, deben ser válidos
        if (lote.calidad != null && !CALIDADES.contains(lote.calidad)) {
            errores.put(CAMPO_CALIDAD, MENSAJE_CALIDAD);
        }
        if (lote.estado != null && !ESTADOS.contains(lote.estado)) {
            errores.put(CAMPO_ESTADO, MENSAJE_ESTADO);
        }

        // 6. Observaciones: opcionales, máximo 400 caracteres
        String observaciones = limpiar(lote.observaciones);
        if (observaciones != null && observaciones.length() > OBSERVACIONES_MAX) {
            errores.put(CAMPO_OBSERVACIONES, MENSAJE_OBSERVACIONES_LARGAS);
        }

        return errores;
    }

    /** true si una pila en esa fase puede producir un lote (MADURACION o FINALIZADA). */
    public static boolean pilaPuedeProducirLote(String fase) {
        return fase != null && FASES_CON_ABONO.contains(fase);
    }

    /**
     * true si los kilos parecen escritos con puntos de miles ("1.700" o "12.500").
     * En Colombia el punto separa los miles, pero FormUtil.decimal() lo lee como punto decimal:
     * "1.700" quedaría en 1,7 kg. Por eso el formulario pide escribirlo sin puntos ("1700").
     * "0.500" o "1.5" no cuentan: ahí el punto sí es decimal.
     */
    public static boolean pareceConPuntosDeMiles(String textoKilos) {
        String limpio = limpiar(textoKilos);
        return limpio != null && PATRON_PUNTOS_DE_MILES.matcher(limpio).matches();
    }

    /**
     * Kilos de abono que todavía se pueden registrar en una pila: residuo recibido menos el abono ya
     * registrado en sus lotes. Nunca es negativo; los valores null cuentan como 0.
     */
    public static double kgDisponibles(Double kgRecibidosPila, Double kgAbonoPila) {
        double recibidos = kgRecibidosPila != null ? kgRecibidosPila : 0;
        double abono = kgAbonoPila != null ? kgAbonoPila : 0;
        return Math.max(0, recibidos - abono);
    }

    // ------------------------------------------------------------------
    // Ayudas privadas
    // ------------------------------------------------------------------

    /** Quita los espacios del inicio y del final; un texto vacío cuenta como "no lo escribió" (null). */
    private static String limpiar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.trim();
        return limpio.isEmpty() ? null : limpio;
    }

    /**
     * true si la fecha "yyyy-MM-dd" existe en el calendario ("2026-02-30" o "2026-13-01" no existen).
     * Igual que RecoleccionValidador.esFechaValida y MonitoreoValidador.esFechaValida.
     */
    private static boolean esFechaReal(String fecha) {
        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        formato.setLenient(false); // sin esto, "2026-02-30" se convertiría en silencio en el 2 de marzo
        formato.setTimeZone(TimeZone.getTimeZone("UTC")); // en UTC todos los días tienen medianoche
        // parse con ParsePosition devuelve null (en vez de lanzar una excepción) si la fecha no existe
        return formato.parse(fecha, new ParsePosition(0)) != null;
    }

    /** "2026-06-08" o "2026-06-08T00:00:00" -> "2026-06-08"; null si no es una fecha con ese formato. */
    private static String soloFecha(String iso) {
        String limpio = limpiar(iso);
        if (limpio == null || limpio.length() < 10) {
            return null;
        }
        String fecha = limpio.substring(0, 10);
        return PATRON_FECHA.matcher(fecha).matches() ? fecha : null;
    }
}
