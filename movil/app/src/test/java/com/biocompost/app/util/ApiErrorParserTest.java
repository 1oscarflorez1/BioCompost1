package com.biocompost.app.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonSyntaxException;

import org.junit.Test;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Response;

/**
 * Pruebas de ApiErrorParser sin Android: se usan desdeCuerpo(...) y desdeExcepcion(...)
 * con los mismos cuerpos que envía el backend (ver backend/core/errores.py).
 */
public class ApiErrorParserTest {

    private static final String CUERPO_422 = "{"
            + "\"detail\": \"Datos no válidos. peso_kg: Debe ser mayor que 0; id_proveedor: Campo obligatorio\","
            + "\"errores\": ["
            + "  {\"campo\": \"peso_kg\", \"mensaje\": \"Debe ser mayor que 0\"},"
            + "  {\"campo\": \"id_proveedor\", \"mensaje\": \"Campo obligatorio\"}"
            + "]}";

    private static final String HTML_RENDER = "<!DOCTYPE html>\n<html><head><title>502 Bad Gateway</title></head>"
            + "<body><h1>Service is waking up</h1></body></html>";

    // ------------------------------------------------------------------
    // Respuestas con cuerpo JSON del backend
    // ------------------------------------------------------------------

    @Test
    public void error422_traeMensajeYErroresPorCampo() {
        ApiError error = ApiErrorParser.desdeCuerpo(422, CUERPO_422);

        assertEquals(422, error.getCodigoHttp());
        assertEquals(ApiError.Tipo.VALIDACION, error.getTipo());
        assertEquals("Datos no válidos. peso_kg: Debe ser mayor que 0; id_proveedor: Campo obligatorio",
                error.getMensaje());
        assertEquals(2, error.getErrores().size());
        assertEquals("Debe ser mayor que 0", error.getErrorDeCampo("peso_kg"));
        assertEquals("Campo obligatorio", error.getErrorDeCampo("id_proveedor"));
        assertNull(error.getErrorDeCampo("observaciones"));
        assertFalse(error.esReintentable());
    }

    @Test
    public void error422_conCampoGeneral() {
        String cuerpo = "{\"detail\": \"Datos no válidos. El motivo es obligatorio\","
                + "\"errores\": [{\"campo\": \"general\", \"mensaje\": \"El motivo es obligatorio\"}]}";

        ApiError error = ApiErrorParser.desdeCuerpo(422, cuerpo);

        assertEquals("El motivo es obligatorio", error.getErrorDeCampo("general"));
    }

    @Test(expected = UnsupportedOperationException.class)
    public void losErroresPorCampoNoSePuedenModificar() {
        ApiError error = ApiErrorParser.desdeCuerpo(422, CUERPO_422);
        error.getErrores().put("otro", "no se debe poder");
    }

    @Test
    public void error422_sinCuerpo_usaMensajePorDefecto() {
        ApiError error = ApiErrorParser.desdeCuerpo(422, null);

        assertEquals(ApiError.Tipo.VALIDACION, error.getTipo());
        assertEquals("Revisa los datos del formulario", error.getMensaje());
        assertTrue(error.getErrores().isEmpty());
    }

    @Test
    public void error400_esReglaDeNegocio() {
        ApiError error = ApiErrorParser.desdeCuerpo(400,
                "{\"detail\": \"Una recolección RECHAZADA no puede asignarse a una pila\"}");

        assertEquals(ApiError.Tipo.REGLA_NEGOCIO, error.getTipo());
        assertEquals("Una recolección RECHAZADA no puede asignarse a una pila", error.getMensaje());
    }

    @Test
    public void error401_sinCuerpo_pideIniciarSesion() {
        ApiError conNull = ApiErrorParser.desdeCuerpo(401, null);
        ApiError conVacio = ApiErrorParser.desdeCuerpo(401, "");

        assertEquals(ApiError.Tipo.NO_AUTORIZADO, conNull.getTipo());
        assertEquals("Tu sesión expiró. Inicia sesión de nuevo", conNull.getMensaje());
        assertEquals(ApiError.Tipo.NO_AUTORIZADO, conVacio.getTipo());
        assertEquals("Tu sesión expiró. Inicia sesión de nuevo", conVacio.getMensaje());
        assertFalse(conNull.esReintentable());
    }

    @Test
    public void error401_conDetail_usaElMensajeDelBackend() {
        ApiError error = ApiErrorParser.desdeCuerpo(401, "{\"detail\": \"Correo o contraseña incorrectos\"}");

        assertEquals(ApiError.Tipo.NO_AUTORIZADO, error.getTipo());
        assertEquals("Correo o contraseña incorrectos", error.getMensaje());
    }

    @Test
    public void error403_esProhibido() {
        ApiError error = ApiErrorParser.desdeCuerpo(403, "{\"detail\": \"El usuario está inactivo\"}");

        assertEquals(ApiError.Tipo.PROHIBIDO, error.getTipo());
        assertEquals("El usuario está inactivo", error.getMensaje());
    }

    @Test
    public void error404_sinDetail_usaMensajePorDefecto() {
        ApiError error = ApiErrorParser.desdeCuerpo(404, "{}");

        assertEquals(ApiError.Tipo.NO_ENCONTRADO, error.getTipo());
        assertEquals("El registro ya no existe", error.getMensaje());
    }

    @Test
    public void error409_esConflicto() {
        ApiError error = ApiErrorParser.desdeCuerpo(409, "{\"detail\": \"Ya existe un lote con ese código\"}");

        assertEquals(ApiError.Tipo.CONFLICTO, error.getTipo());
        assertEquals("Ya existe un lote con ese código", error.getMensaje());
    }

    @Test
    public void detailComoArreglo_formatoPorDefectoDeFastApi_usaElPrimerMsg() {
        String cuerpo = "{\"detail\": [{\"loc\": [\"body\", \"peso_kg\"], \"msg\": \"Field required\", \"type\": \"missing\"},"
                + "{\"loc\": [\"body\", \"fecha\"], \"msg\": \"Otro error\", \"type\": \"missing\"}]}";

        ApiError error = ApiErrorParser.desdeCuerpo(422, cuerpo);

        assertEquals("Field required", error.getMensaje());
    }

    @Test
    public void jsonQueNoEsObjeto_usaMensajePorDefecto() {
        ApiError error = ApiErrorParser.desdeCuerpo(400, "[1, 2, 3]");

        assertEquals(ApiError.Tipo.REGLA_NEGOCIO, error.getTipo());
        assertEquals("La operación no cumple las reglas del proceso", error.getMensaje());
    }

    // ------------------------------------------------------------------
    // Errores 5xx: base de datos caída vs. servidor dormido (Render)
    // ------------------------------------------------------------------

    @Test
    public void error503_conJson_esBaseDeDatosNoDisponible() {
        ApiError error = ApiErrorParser.desdeCuerpo(503,
                "{\"detail\": \"La base de datos no está disponible. Intente más tarde\"}");

        assertEquals(ApiError.Tipo.BD_NO_DISPONIBLE, error.getTipo());
        assertEquals("La base de datos no está disponible. Intente más tarde", error.getMensaje());
        assertTrue(error.esReintentable());
    }

    @Test
    public void error503_conHtml_esServidorDormido() {
        ApiError error = ApiErrorParser.desdeCuerpo(503, HTML_RENDER);

        assertEquals(503, error.getCodigoHttp());
        assertEquals(ApiError.Tipo.SERVIDOR_DORMIDO, error.getTipo());
        assertEquals("El servidor está despertando. Intenta de nuevo en un minuto", error.getMensaje());
        assertTrue(error.esReintentable());
    }

    @Test
    public void error502_sinCuerpo_esServidorDormido() {
        ApiError error = ApiErrorParser.desdeCuerpo(502, null);

        assertEquals(ApiError.Tipo.SERVIDOR_DORMIDO, error.getTipo());
    }

    @Test
    public void error504_textoPlano_esServidorDormido() {
        ApiError error = ApiErrorParser.desdeCuerpo(504, "Gateway Timeout");

        assertEquals(ApiError.Tipo.SERVIDOR_DORMIDO, error.getTipo());
    }

    @Test
    public void error500_esErrorDelServidor() {
        ApiError conDetail = ApiErrorParser.desdeCuerpo(500, "{\"detail\": \"Error interno del servidor\"}");
        ApiError sinCuerpo = ApiErrorParser.desdeCuerpo(500, null);

        assertEquals(ApiError.Tipo.SERVIDOR, conDetail.getTipo());
        assertEquals("Error interno del servidor", conDetail.getMensaje());
        assertEquals("Error inesperado del servidor", sinCuerpo.getMensaje());
        assertTrue(conDetail.esReintentable());
    }

    @Test
    public void codigoNoContemplado_esDesconocido() {
        ApiError error = ApiErrorParser.desdeCuerpo(418, null);

        assertEquals(ApiError.Tipo.DESCONOCIDO, error.getTipo());
        assertEquals("Ocurrió un error inesperado", error.getMensaje());
    }

    @Test
    public void desdeRespuesta_leeElCuerpoDeErrorDeRetrofit() {
        Response<Object> respuesta = Response.error(422,
                ResponseBody.create(CUERPO_422, MediaType.get("application/json")));

        ApiError error = ApiErrorParser.desdeRespuesta(respuesta);

        assertEquals(422, error.getCodigoHttp());
        assertEquals(ApiError.Tipo.VALIDACION, error.getTipo());
        assertEquals("Debe ser mayor que 0", error.getErrorDeCampo("peso_kg"));
    }

    // ------------------------------------------------------------------
    // Excepciones (no hubo respuesta HTTP)
    // ------------------------------------------------------------------

    @Test
    public void tiempoAgotado_esServidorDormido() {
        ApiError error = ApiErrorParser.desdeExcepcion(new SocketTimeoutException("timeout"));

        assertEquals(0, error.getCodigoHttp());
        assertEquals(ApiError.Tipo.SERVIDOR_DORMIDO, error.getTipo());
        assertEquals("El servidor está tardando en responder (puede estar despertando). Intenta de nuevo",
                error.getMensaje());
        assertTrue(error.esReintentable());
    }

    @Test
    public void sinRed_esSinRed() {
        ApiError sinDns = ApiErrorParser.desdeExcepcion(new UnknownHostException("biocompost-api.onrender.com"));
        ApiError sinConexion = ApiErrorParser.desdeExcepcion(new ConnectException("Failed to connect"));

        assertEquals(ApiError.Tipo.SIN_RED, sinDns.getTipo());
        assertEquals("Sin conexión a internet. Revisa tu red e intenta de nuevo", sinDns.getMensaje());
        assertEquals(ApiError.Tipo.SIN_RED, sinConexion.getTipo());
        assertTrue(sinDns.esReintentable());
    }

    @Test
    public void jsonDistintoAlDto_esRespuestaInesperada() {
        ApiError porGson = ApiErrorParser.desdeExcepcion(
                new JsonSyntaxException("Expected BEGIN_OBJECT but was STRING"));
        ApiError porEstado = ApiErrorParser.desdeExcepcion(new IllegalStateException("Expected BEGIN_ARRAY"));

        assertEquals(ApiError.Tipo.RESPUESTA_INESPERADA, porGson.getTipo());
        assertEquals("Respuesta inesperada del servidor", porGson.getMensaje());
        assertEquals(ApiError.Tipo.RESPUESTA_INESPERADA, porEstado.getTipo());
        assertFalse(porGson.esReintentable());
    }

    @Test
    public void otraExcepcion_esDesconocido() {
        ApiError error = ApiErrorParser.desdeExcepcion(new RuntimeException("algo raro"));

        assertEquals(ApiError.Tipo.DESCONOCIDO, error.getTipo());
        assertEquals("Ocurrió un error inesperado", error.getMensaje());
        assertTrue(error.esReintentable());
    }

    @Test
    public void excepcionNull_esDesconocido() {
        ApiError error = ApiErrorParser.desdeExcepcion(null);

        assertEquals(ApiError.Tipo.DESCONOCIDO, error.getTipo());
    }

    // ------------------------------------------------------------------
    // ApiError
    // ------------------------------------------------------------------

    @Test
    public void deMensaje_noTieneCodigoNiErrores() {
        ApiError error = ApiError.deMensaje(ApiError.Tipo.DESCONOCIDO, "El inicio de sesión no está configurado");

        assertEquals(0, error.getCodigoHttp());
        assertEquals("El inicio de sesión no está configurado", error.getMensaje());
        assertTrue(error.getErrores().isEmpty());
        assertNull(error.getErrorDeCampo("peso_kg"));
    }
}
