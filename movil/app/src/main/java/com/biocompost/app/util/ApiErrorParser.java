package com.biocompost.app.util;

import android.util.Log;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.stream.MalformedJsonException;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.LinkedHashMap;
import java.util.Map;

import okhttp3.ResponseBody;
import retrofit2.Response;

/**
 * Convierte las respuestas de error de la API y las excepciones de red en un ApiError.
 *
 * El backend SIEMPRE responde los errores como JSON {"detail": "mensaje en español"}; los 422 traen además
 * "errores": [{"campo": "peso_kg", "mensaje": "Debe ser mayor que 0"}].
 * Render (plan gratis) puede responder 502/503 con una página HTML mientras despierta (~50 s).
 *
 * desdeCuerpo(...) no usa clases de Android, por eso se prueba con JUnit (ApiErrorParserTest).
 */
public final class ApiErrorParser {

    private static final String TAG = "ApiErrorParser";

    // Mensajes cuando el backend no envía "detail"
    static final String MENSAJE_400 = "La operación no cumple las reglas del proceso";
    static final String MENSAJE_401 = "Tu sesión expiró. Inicia sesión de nuevo";
    static final String MENSAJE_403 = "No tienes permiso para esta acción";
    static final String MENSAJE_404 = "El registro ya no existe";
    static final String MENSAJE_409 = "El registro entra en conflicto con datos existentes";
    static final String MENSAJE_422 = "Revisa los datos del formulario";
    static final String MENSAJE_5XX = "Error inesperado del servidor";
    static final String MENSAJE_BD_NO_DISPONIBLE =
            "El servicio no está disponible en este momento. Intenta de nuevo en unos minutos";
    static final String MENSAJE_SERVIDOR_DORMIDO = "El servidor está despertando. Intenta de nuevo en un minuto";

    // Mensajes de las excepciones (no hubo respuesta HTTP)
    static final String MENSAJE_TIEMPO_AGOTADO =
            "El servidor está tardando en responder (puede estar despertando). Intenta de nuevo";
    static final String MENSAJE_RESPUESTA_INESPERADA = "Respuesta inesperada del servidor";
    static final String MENSAJE_SIN_RED = "Sin conexión a internet. Revisa tu red e intenta de nuevo";
    static final String MENSAJE_DESCONOCIDO = "Ocurrió un error inesperado";

    private ApiErrorParser() {
    }

    /** Lee el cuerpo de error de una respuesta de Retrofit (4xx / 5xx) y lo convierte en ApiError. */
    public static ApiError desdeRespuesta(Response<?> respuesta) {
        if (respuesta == null) {
            return ApiError.deMensaje(ApiError.Tipo.DESCONOCIDO, MENSAJE_DESCONOCIDO);
        }
        String cuerpo = null;
        ResponseBody cuerpoError = respuesta.errorBody();
        if (cuerpoError != null) {
            try {
                cuerpo = cuerpoError.string(); // string() también cierra el cuerpo
            } catch (IOException e) {
                cuerpo = null; // no se pudo leer: se usa el mensaje por defecto del código
            }
        }
        return desdeCuerpo(respuesta.code(), cuerpo);
    }

    /**
     * Convierte un código HTTP y el texto del cuerpo en un ApiError.
     *
     * @param codigoHttp código de la respuesta (400, 401, 422, 503...)
     * @param cuerpo     texto del cuerpo; puede ser null, vacío, JSON o HTML
     */
    public static ApiError desdeCuerpo(int codigoHttp, String cuerpo) {
        JsonObject json = leerObjetoJson(cuerpo);

        String detalle = null;
        Map<String, String> errores = new LinkedHashMap<>();
        if (json != null) {
            detalle = leerDetalle(json.get("detail"));
            leerErroresPorCampo(json.get("errores"), errores);
        }

        ApiError.Tipo tipo;
        String mensajePorDefecto;

        if (codigoHttp == 400) {
            tipo = ApiError.Tipo.REGLA_NEGOCIO;
            mensajePorDefecto = MENSAJE_400;
        } else if (codigoHttp == 401) {
            tipo = ApiError.Tipo.NO_AUTORIZADO;
            mensajePorDefecto = MENSAJE_401;
        } else if (codigoHttp == 403) {
            tipo = ApiError.Tipo.PROHIBIDO;
            mensajePorDefecto = MENSAJE_403;
        } else if (codigoHttp == 404) {
            tipo = ApiError.Tipo.NO_ENCONTRADO;
            mensajePorDefecto = MENSAJE_404;
        } else if (codigoHttp == 409) {
            tipo = ApiError.Tipo.CONFLICTO;
            mensajePorDefecto = MENSAJE_409;
        } else if (codigoHttp == 422) {
            tipo = ApiError.Tipo.VALIDACION;
            mensajePorDefecto = MENSAJE_422;
        } else if (codigoHttp == 503 && json != null) {
            // El backend respondió en JSON: la API está despierta pero la base de datos (u otro servicio) no
            tipo = ApiError.Tipo.BD_NO_DISPONIBLE;
            mensajePorDefecto = MENSAJE_BD_NO_DISPONIBLE;
        } else if ((codigoHttp == 502 || codigoHttp == 503 || codigoHttp == 504) && json == null) {
            // Página HTML (o sin cuerpo) del proxy de Render: el servidor está despertando
            return new ApiError(codigoHttp, ApiError.Tipo.SERVIDOR_DORMIDO, MENSAJE_SERVIDOR_DORMIDO, null);
        } else if (codigoHttp >= 500 && codigoHttp <= 599) {
            tipo = ApiError.Tipo.SERVIDOR;
            mensajePorDefecto = MENSAJE_5XX;
        } else {
            tipo = ApiError.Tipo.DESCONOCIDO;
            mensajePorDefecto = MENSAJE_DESCONOCIDO;
        }

        String mensaje = esVacio(detalle) ? mensajePorDefecto : detalle;
        return new ApiError(codigoHttp, tipo, mensaje, errores);
    }

    /** Convierte una excepción de Retrofit/OkHttp (no hubo respuesta HTTP válida) en ApiError. */
    public static ApiError desdeExcepcion(Throwable t) {
        // SocketTimeoutException es un tipo de IOException: se revisa primero
        if (t instanceof SocketTimeoutException) {
            return ApiError.deMensaje(ApiError.Tipo.SERVIDOR_DORMIDO, MENSAJE_TIEMPO_AGOTADO);
        }
        // El JSON de la respuesta no coincide con el DTO (un error de programación, no de red).
        // MalformedJsonException también es IOException, por eso se revisa antes.
        if (t instanceof JsonParseException || t instanceof IllegalStateException
                || t instanceof MalformedJsonException) {
            Log.e(TAG, "La respuesta del servidor no tiene el formato esperado", t);
            return ApiError.deMensaje(ApiError.Tipo.RESPUESTA_INESPERADA, MENSAJE_RESPUESTA_INESPERADA);
        }
        if (t instanceof IOException) {
            Log.w(TAG, "Fallo de red: " + t);
            return ApiError.deMensaje(ApiError.Tipo.SIN_RED, MENSAJE_SIN_RED);
        }
        if (t != null) {
            Log.e(TAG, "Error inesperado en la petición", t);
        }
        return ApiError.deMensaje(ApiError.Tipo.DESCONOCIDO, MENSAJE_DESCONOCIDO);
    }

    // ------------------------------------------------------------------
    // Ayudas privadas
    // ------------------------------------------------------------------

    /** Devuelve el cuerpo como objeto JSON, o null si está vacío o no es un objeto JSON (por ejemplo, HTML). */
    private static JsonObject leerObjetoJson(String cuerpo) {
        if (esVacio(cuerpo)) {
            return null;
        }
        try {
            JsonElement elemento = JsonParser.parseString(cuerpo);
            return elemento.isJsonObject() ? elemento.getAsJsonObject() : null;
        } catch (RuntimeException e) {
            // JsonParseException u otro problema al leer: no es JSON válido
            return null;
        }
    }

    /**
     * "detail" puede ser un texto (formato del backend de BioCompost) o un arreglo
     * (formato por defecto de FastAPI: [{"loc": [...], "msg": "...", "type": "..."}]).
     */
    private static String leerDetalle(JsonElement detalle) {
        if (detalle == null || detalle.isJsonNull()) {
            return null;
        }
        if (detalle.isJsonPrimitive() && detalle.getAsJsonPrimitive().isString()) {
            return detalle.getAsString();
        }
        if (detalle.isJsonArray()) {
            JsonArray lista = detalle.getAsJsonArray();
            if (lista.size() > 0 && lista.get(0).isJsonObject()) {
                return leerTexto(lista.get(0).getAsJsonObject().get("msg"));
            }
        }
        return null;
    }

    /** Llena el mapa campo -> mensaje con el arreglo "errores" de los 422. */
    private static void leerErroresPorCampo(JsonElement lista, Map<String, String> errores) {
        if (lista == null || !lista.isJsonArray()) {
            return;
        }
        for (JsonElement elemento : lista.getAsJsonArray()) {
            if (!elemento.isJsonObject()) {
                continue;
            }
            JsonObject error = elemento.getAsJsonObject();
            String campo = leerTexto(error.get("campo"));
            String mensaje = leerTexto(error.get("mensaje"));
            // Si un campo trae varios errores, se conserva el primero
            if (campo != null && mensaje != null && !errores.containsKey(campo)) {
                errores.put(campo, mensaje);
            }
        }
    }

    private static String leerTexto(JsonElement elemento) {
        if (elemento != null && elemento.isJsonPrimitive() && elemento.getAsJsonPrimitive().isString()) {
            return elemento.getAsString();
        }
        return null;
    }

    private static boolean esVacio(String texto) {
        return texto == null || texto.trim().isEmpty();
    }
}
