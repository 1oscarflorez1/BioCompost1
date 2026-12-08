package com.biocompost.app.ui.recolecciones;

import com.biocompost.app.data.remote.dto.RecoleccionRequest;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Validación local del formulario de recolección, con las MISMAS reglas que el backend
 * (backend/schemas/recoleccion.py, clase RecoleccionEntrada). Así el usuario ve el error en cada
 * campo sin esperar al servidor; si algo se escapara, el backend responde 422 y el formulario lo
 * marca igual (FormUtil.marcarErroresDeCampo).
 *
 * Es Java puro (sin clases de Android ni R): se prueba con JUnit en RecoleccionValidadorTest.
 * Las claves del mapa son los nombres de los campos en la API, los mismos que usa el backend en los 422.
 *
 * Diferencia con el backend: el backend revisa las reglas entre campos (RECHAZADO sin pila, motivo
 * obligatorio) solo cuando cada campo ya es válido; aquí se reportan todos los errores de una vez.
 */
public final class RecoleccionValidador {

    // ----- Clasificaciones (models/catalogos.py, Clasificacion) -----
    public static final String APTO = "APTO";
    public static final String CONDICIONADO = "CONDICIONADO";
    public static final String RECHAZADO = "RECHAZADO";

    /** Clasificaciones permitidas, en el orden en que se muestran en el desplegable. */
    public static final List<String> CLASIFICACIONES =
            Collections.unmodifiableList(Arrays.asList(APTO, CONDICIONADO, RECHAZADO));

    /** Tipos de residuo permitidos (models/catalogos.py, TipoResiduo), en el orden del desplegable. */
    public static final List<String> TIPOS_RESIDUO = Collections.unmodifiableList(
            Arrays.asList("FRUTAS", "HORTALIZAS", "ESTIERCOL", "BAGAZO", "MIXTO"));

    /** peso_kg: Field(gt=0, le=50000). */
    public static final double PESO_MAXIMO_KG = 50000;

    /** observaciones: Field(max_length=400). */
    public static final int MAX_OBSERVACIONES = 400;

    // ----- Mensajes (los que también envía el backend se escriben igual) -----
    public static final String ERROR_PROVEEDOR = "Elige el proveedor";
    public static final String ERROR_FECHA_OBLIGATORIA = "Elige la fecha de la recolección";
    public static final String ERROR_FECHA_FORMATO = "Fecha no válida (usa el formato AAAA-MM-DD)";
    public static final String ERROR_FECHA_FUTURA = "La fecha no puede ser posterior a hoy";
    public static final String ERROR_PESO_OBLIGATORIO = "Escribe el peso en kilogramos";
    public static final String ERROR_PESO_NO_NUMERO = "Escribe un número válido";
    public static final String ERROR_PESO_MINIMO = "Debe ser mayor que 0";
    public static final String ERROR_PESO_MAXIMO = "Debe ser menor o igual a 50.000 kg";
    public static final String ERROR_TIPO_OBLIGATORIO = "Elige el tipo de residuo";
    public static final String ERROR_TIPO_NO_PERMITIDO = "Tipo de residuo no permitido";
    public static final String ERROR_CLASIFICACION_NO_PERMITIDA = "Clasificación no permitida";
    public static final String ERROR_PILA_NO_VALIDA = "Pila no válida";
    public static final String ERROR_PILA_RECHAZADO =
            "Un residuo rechazado no puede asignarse a una pila de compostaje";
    public static final String ERROR_OBSERVACIONES_LARGAS = "Debe tener máximo 400 caracteres";
    public static final String ERROR_MOTIVO_OBLIGATORIO =
            "Escribe el motivo de la clasificación Condicionado o Rechazado";

    private RecoleccionValidador() {
        // Solo métodos estáticos
    }

    /**
     * Revisa los datos antes de enviarlos con POST o PUT.
     *
     * @param datos  lo que el usuario llenó (los null son campos vacíos)
     * @param hoyIso la fecha de hoy "yyyy-MM-dd" (en la app, Formatos.hoyIso()); si es null no se
     *               revisa la fecha futura
     * @return campo de la API -> mensaje, en el orden de los campos del formulario. Vacío si todo está bien.
     */
    public static Map<String, String> validar(RecoleccionRequest datos, String hoyIso) {
        Map<String, String> errores = new LinkedHashMap<>();
        if (datos == null) {
            datos = new RecoleccionRequest(); // todo vacío: se reportan los obligatorios
        }

        // id_proveedor: obligatorio (Field(gt=0))
        if (datos.idProveedor == null || datos.idProveedor <= 0) {
            errores.put("id_proveedor", ERROR_PROVEEDOR);
        }

        // fecha_recoleccion: obligatoria, una fecha real "yyyy-MM-dd" y no posterior a hoy (fecha_no_futura)
        String fecha = datos.fechaRecoleccion != null ? datos.fechaRecoleccion.trim() : "";
        if (fecha.isEmpty()) {
            errores.put("fecha_recoleccion", ERROR_FECHA_OBLIGATORIA);
        } else if (!esFechaValida(fecha)) {
            errores.put("fecha_recoleccion", ERROR_FECHA_FORMATO);
        } else if (hoyIso != null && fecha.compareTo(hoyIso) > 0) {
            // Con el formato "yyyy-MM-dd", comparar como texto da el mismo orden que comparar fechas
            errores.put("fecha_recoleccion", ERROR_FECHA_FUTURA);
        }

        // peso_kg: obligatorio, mayor que 0 y hasta 50.000 kg
        Double peso = datos.pesoKg;
        if (peso == null) {
            errores.put("peso_kg", ERROR_PESO_OBLIGATORIO);
        } else if (peso.isNaN() || peso.isInfinite()) {
            errores.put("peso_kg", ERROR_PESO_NO_NUMERO);
        } else if (peso <= 0) {
            errores.put("peso_kg", ERROR_PESO_MINIMO);
        } else if (peso > PESO_MAXIMO_KG) {
            errores.put("peso_kg", ERROR_PESO_MAXIMO);
        }

        // tipo_residuo: obligatorio y uno de los del catálogo
        if (datos.tipoResiduo == null || datos.tipoResiduo.trim().isEmpty()) {
            errores.put("tipo_residuo", ERROR_TIPO_OBLIGATORIO);
        } else if (!TIPOS_RESIDUO.contains(datos.tipoResiduo)) {
            errores.put("tipo_residuo", ERROR_TIPO_NO_PERMITIDO);
        }

        // clasificacion: si no se envía (null), Gson no la manda y el backend usa APTO
        String clasificacion = datos.clasificacion != null ? datos.clasificacion : APTO;
        boolean clasificacionValida = CLASIFICACIONES.contains(clasificacion);
        if (!clasificacionValida) {
            errores.put("clasificacion", ERROR_CLASIFICACION_NO_PERMITIDA);
        }

        // id_pila: opcional (Field(gt=0)); un residuo RECHAZADO no puede llevar pila
        if (datos.idPila != null) {
            if (datos.idPila <= 0) {
                errores.put("id_pila", ERROR_PILA_NO_VALIDA);
            } else if (RECHAZADO.equals(clasificacion)) {
                errores.put("id_pila", ERROR_PILA_RECHAZADO);
            }
        }

        // observaciones: máximo 400 caracteres, y obligatorias (el motivo) si no es APTO.
        // El backend quita los espacios del inicio y del final y toma el texto vacío como null.
        String observaciones = datos.observaciones != null ? datos.observaciones.trim() : "";
        if (observaciones.length() > MAX_OBSERVACIONES) {
            errores.put("observaciones", ERROR_OBSERVACIONES_LARGAS);
        } else if (observaciones.isEmpty() && clasificacionValida && !APTO.equals(clasificacion)) {
            errores.put("observaciones", ERROR_MOTIVO_OBLIGATORIO);
        }

        return errores;
    }

    /**
     * true si el texto es una fecha que existe, escrita "yyyy-MM-dd" (como la acepta el backend).
     * Primero se revisa la forma (4-2-2 dígitos) y después que el día exista en el calendario:
     * "2026-02-30" o "2026-13-01" no son válidas.
     */
    static boolean esFechaValida(String fecha) {
        if (fecha == null || !fecha.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return false;
        }
        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        formato.setLenient(false); // sin esto, "2026-02-30" se convertiría en silencio en el 2 de marzo
        formato.setTimeZone(TimeZone.getTimeZone("UTC")); // en UTC todos los días tienen medianoche
        // parse con ParsePosition devuelve null (en vez de lanzar una excepción) si la fecha no existe
        return formato.parse(fecha, new ParsePosition(0)) != null;
    }
}
