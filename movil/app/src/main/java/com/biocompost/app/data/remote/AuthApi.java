package com.biocompost.app.data.remote;

import com.biocompost.app.data.remote.dto.FirebaseLoginRequest;
import com.biocompost.app.data.remote.dto.LoginRequest;
import com.biocompost.app.data.remote.dto.SaludDto;
import com.biocompost.app.data.remote.dto.TokenRespuesta;
import com.biocompost.app.data.remote.dto.UsuarioSesion;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;

/** Autenticación y estado del servidor. Las rutas van SIN barra inicial (la BASE_URL ya termina en "/"). */
public interface AuthApi {

    /** Login directo con correo y contraseña de la API (solo modo desarrollo). */
    @POST("api/auth/login")
    Call<TokenRespuesta> login(@Body LoginRequest body);

    /** Cambia el ID token de Firebase por el JWT de la API. */
    @POST("api/auth/firebase")
    Call<TokenRespuesta> loginFirebase(@Body FirebaseLoginRequest body);

    @GET("api/auth/me")
    Call<UsuarioSesion> me();

    /** Ruta pública: sirve para "despertar" el servidor de Render. */
    @GET("api/salud")
    Call<SaludDto> salud();
}
