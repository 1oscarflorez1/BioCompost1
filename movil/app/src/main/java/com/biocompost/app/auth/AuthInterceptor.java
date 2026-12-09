package com.biocompost.app.auth;

import androidx.annotation.NonNull;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Interceptor de OkHttp que:
 * 1. Agrega "Authorization: Bearer <jwt>" a todas las peticiones, menos a las rutas públicas.
 * 2. Si la API responde 401 a una petición que llevaba token, avisa que la sesión expiró.
 */
public class AuthInterceptor implements Interceptor {

    /** Rutas que no necesitan token (el login no debe enviar un token viejo). */
    private static final String[] RUTAS_PUBLICAS = {"/api/auth/login", "/api/auth/firebase", "/api/salud"};

    private final SessionManager sesion;

    public AuthInterceptor(SessionManager sesion) {
        this.sesion = sesion;
    }

    @NonNull
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        Request peticion = chain.request();
        String jwt = sesion.getJwt();
        boolean seAgregoToken = false;

        if (jwt != null && !esRutaPublica(peticion.url().encodedPath())) {
            peticion = peticion.newBuilder()
                    .header("Authorization", "Bearer " + jwt)
                    .build();
            seAgregoToken = true;
        }

        Response respuesta = chain.proceed(peticion);

        if (respuesta.code() == 401 && seAgregoToken) {
            SessionEvents.notificarSesionExpirada();
        }
        return respuesta;
    }

    /** Se compara el final de la ruta por si la BASE_URL algún día incluye un prefijo. */
    private static boolean esRutaPublica(String ruta) {
        for (String publica : RUTAS_PUBLICAS) {
            if (ruta.endsWith(publica)) {
                return true;
            }
        }
        return false;
    }
}
