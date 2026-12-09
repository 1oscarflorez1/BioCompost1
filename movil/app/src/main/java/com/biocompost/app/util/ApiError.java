package com.biocompost.app.util;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Error de una petición, ya traducido para mostrarlo al usuario.
 *
 * - getMensaje(): texto en español listo para un Snackbar o para la vista de error
 *   (normalmente es el "detail" que envía el backend).
 * - getErrores(): en los 422 (formulario inválido) trae el error de cada campo, por ejemplo
 *   "peso_kg" -> "Debe ser mayor que 0". Uso: til_peso.setError(error.getErrorDeCampo("peso_kg")).
 * - getTipo(): para decidir qué mostrar (ícono, título, si se puede reintentar).
 *
 * Los ApiError se crean con ApiErrorParser (respuestas HTTP y excepciones) o con deMensaje(...).
 */
public final class ApiError {

    public enum Tipo {
        /** No hay internet o no se pudo conectar con el servidor. */
        SIN_RED,
        /** Render (plan gratis) está despertando: respuesta 502/503/504 sin JSON o tiempo de espera agotado. */
        SERVIDOR_DORMIDO,
        /** 401: sesión vencida o credenciales incorrectas. */
        NO_AUTORIZADO,
        /** 403: el rol no tiene permiso o el usuario está inactivo. */
        PROHIBIDO,
        /** 404: el registro no existe. */
        NO_ENCONTRADO,
        /** 409: dato duplicado o registro con datos asociados. */
        CONFLICTO,
        /** 422: datos del formulario no válidos (ver getErrores()). */
        VALIDACION,
        /** 400: la operación no cumple una regla del proceso. */
        REGLA_NEGOCIO,
        /** 503 con JSON: la base de datos (u otro servicio del backend) no está disponible. */
        BD_NO_DISPONIBLE,
        /** Otro error 5xx del servidor. */
        SERVIDOR,
        /** La respuesta llegó pero no tiene el formato esperado (JSON distinto al DTO). */
        RESPUESTA_INESPERADA,
        /** Cualquier otro caso. */
        DESCONOCIDO
    }

    private static final String MENSAJE_POR_DEFECTO = "Ocurrió un error inesperado";

    private final int codigoHttp;
    private final Tipo tipo;
    private final String mensaje;
    private final Map<String, String> errores;

    /**
     * @param codigoHttp código HTTP de la respuesta (0 si el error no viene de una respuesta HTTP)
     * @param errores    errores por campo (puede ser null); se guarda una copia que no se puede modificar
     */
    public ApiError(int codigoHttp, Tipo tipo, String mensaje, Map<String, String> errores) {
        this.codigoHttp = codigoHttp;
        this.tipo = tipo != null ? tipo : Tipo.DESCONOCIDO;
        this.mensaje = (mensaje == null || mensaje.trim().isEmpty()) ? MENSAJE_POR_DEFECTO : mensaje;
        if (errores == null || errores.isEmpty()) {
            this.errores = Collections.emptyMap();
        } else {
            this.errores = Collections.unmodifiableMap(new LinkedHashMap<>(errores));
        }
    }

    /** Crea un error que no viene de una respuesta HTTP (código 0, sin errores por campo). */
    public static ApiError deMensaje(Tipo tipo, String mensaje) {
        return new ApiError(0, tipo, mensaje, null);
    }

    public int getCodigoHttp() {
        return codigoHttp;
    }

    public Tipo getTipo() {
        return tipo;
    }

    public String getMensaje() {
        return mensaje;
    }

    /** Errores por campo (campo -> mensaje). Nunca es null; no se puede modificar. */
    public Map<String, String> getErrores() {
        return errores;
    }

    /** Mensaje de error de un campo del formulario, o null si ese campo no tiene error. */
    public String getErrorDeCampo(String campo) {
        return errores.get(campo);
    }

    /**
     * true si tiene sentido mostrar el botón "Reintentar": el problema puede desaparecer solo
     * (red, servidor despertando, base de datos caída, fallas del servidor).
     */
    public boolean esReintentable() {
        switch (tipo) {
            case SIN_RED:
            case SERVIDOR_DORMIDO:
            case BD_NO_DISPONIBLE:
            case SERVIDOR:
            case DESCONOCIDO:
                return true;
            default:
                return false;
        }
    }

    @Override
    public String toString() {
        return "ApiError{codigoHttp=" + codigoHttp + ", tipo=" + tipo + ", mensaje='" + mensaje
                + "', errores=" + errores + "}";
    }
}
