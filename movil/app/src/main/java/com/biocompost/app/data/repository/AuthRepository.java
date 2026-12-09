package com.biocompost.app.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.biocompost.app.BuildConfig;
import com.biocompost.app.auth.FirebaseAuthManager;
import com.biocompost.app.auth.SessionManager;
import com.biocompost.app.data.remote.ApiClient;
import com.biocompost.app.data.remote.AuthApi;
import com.biocompost.app.data.remote.dto.FirebaseLoginRequest;
import com.biocompost.app.data.remote.dto.LoginRequest;
import com.biocompost.app.data.remote.dto.SaludDto;
import com.biocompost.app.data.remote.dto.TokenRespuesta;
import com.biocompost.app.util.ApiError;
import com.biocompost.app.util.ApiErrorParser;
import com.biocompost.app.util.Resource;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Inicio y cierre de sesión.
 *
 * Flujo normal (con google-services.json):
 *   correo + contraseña -> Firebase -> ID token -> POST api/auth/firebase -> JWT de la API.
 * Modo desarrollo (build debug SIN Firebase configurado):
 *   correo + contraseña -> POST api/auth/login -> JWT de la API.
 *
 * En ambos casos el JWT y el usuario se guardan con SessionManager.
 */
public class AuthRepository extends BaseRepository {

    private final Context contexto;
    private final AuthApi api;
    private final SessionManager sesion;
    private final FirebaseAuthManager firebase;

    public AuthRepository(Context ctx) {
        contexto = ctx.getApplicationContext();
        api = ApiClient.crear(contexto, AuthApi.class);
        sesion = SessionManager.get(contexto);
        firebase = FirebaseAuthManager.get(contexto);
    }

    public LiveData<Resource<TokenRespuesta>> iniciarSesion(String correo, String contrasena) {
        MutableLiveData<Resource<TokenRespuesta>> resultado = new MutableLiveData<>();
        resultado.setValue(Resource.loading());

        if (firebase.estaConfigurado()) {
            firebase.iniciarSesion(correo, contrasena, new FirebaseAuthManager.Resultado<String>() {
                @Override
                public void alExito(String idToken) {
                    solicitarToken(api.loginFirebase(new FirebaseLoginRequest(idToken)), true, resultado);
                }

                @Override
                public void alError(String mensaje) {
                    resultado.setValue(Resource.error(errorDeFirebase(mensaje)));
                }
            });
        } else if (BuildConfig.DEBUG) {
            // Modo desarrollo: Firebase no está configurado, se usa el login directo de la API
            String correoLimpio = correo != null ? correo.trim() : null;
            solicitarToken(api.login(new LoginRequest(correoLimpio, contrasena)), false, resultado);
        } else {
            resultado.setValue(Resource.error(
                    ApiError.deMensaje(ApiError.Tipo.DESCONOCIDO, "El inicio de sesión no está configurado")));
        }
        return resultado;
    }

    /**
     * Pide un JWT nuevo a la API usando la sesión de Firebase que sigue abierta en el dispositivo
     * (la usa el Splash cuando el JWT guardado ya venció).
     */
    public LiveData<Resource<TokenRespuesta>> renovarSesion() {
        MutableLiveData<Resource<TokenRespuesta>> resultado = new MutableLiveData<>();
        resultado.setValue(Resource.loading());

        if (!usaFirebase() || !hayUsuarioFirebase()) {
            resultado.setValue(Resource.error(
                    ApiError.deMensaje(ApiError.Tipo.NO_AUTORIZADO, "Inicia sesión para continuar")));
            return resultado;
        }

        firebase.obtenerIdToken(true, new FirebaseAuthManager.Resultado<String>() {
            @Override
            public void alExito(String idToken) {
                solicitarToken(api.loginFirebase(new FirebaseLoginRequest(idToken)), true, resultado);
            }

            @Override
            public void alError(String mensaje) {
                resultado.setValue(Resource.error(errorDeFirebase(mensaje)));
            }
        });
        return resultado;
    }

    public boolean usaFirebase() {
        return firebase.estaConfigurado();
    }

    public boolean hayUsuarioFirebase() {
        return firebase.hayUsuario();
    }

    /** Cierra la sesión de Firebase (si está configurado) y borra el JWT guardado. */
    public void cerrarSesion() {
        firebase.cerrarSesion();
        sesion.limpiar();
    }

    /**
     * Hace una petición a api/salud sin esperar el resultado. Sirve para que el servidor de
     * Render (plan gratis) empiece a despertar mientras el usuario ve el splash o escribe su correo.
     */
    public void despertarServidor() {
        api.salud().enqueue(new Callback<SaludDto>() {
            @Override
            public void onResponse(@NonNull Call<SaludDto> call, @NonNull Response<SaludDto> respuesta) {
                // No se necesita el resultado
            }

            @Override
            public void onFailure(@NonNull Call<SaludDto> call, @NonNull Throwable t) {
                // Se ignora: la pantalla que necesite datos mostrará su propio error
            }
        });
    }

    /**
     * Envía la petición de login (directo o con Firebase), guarda la sesión si todo sale bien
     * y publica el resultado en el LiveData.
     */
    private void solicitarToken(Call<TokenRespuesta> llamada, boolean viaFirebase,
                                MutableLiveData<Resource<TokenRespuesta>> resultado) {
        llamada.enqueue(new Callback<TokenRespuesta>() {
            @Override
            public void onResponse(@NonNull Call<TokenRespuesta> call, @NonNull Response<TokenRespuesta> respuesta) {
                TokenRespuesta token = respuesta.body();
                if (respuesta.isSuccessful() && token != null && token.accessToken != null) {
                    sesion.guardar(token);
                    resultado.setValue(Resource.success(token));
                } else if (respuesta.isSuccessful()) {
                    resultado.setValue(Resource.error(ApiError.deMensaje(
                            ApiError.Tipo.RESPUESTA_INESPERADA, "Respuesta inesperada del servidor")));
                } else {
                    // 401: token de Firebase inválido; 403: correo no verificado, no registrado o inactivo.
                    // En esos casos se cierra Firebase para no reintentar con la misma cuenta.
                    if (viaFirebase && (respuesta.code() == 401 || respuesta.code() == 403)) {
                        firebase.cerrarSesion();
                    }
                    resultado.setValue(Resource.error(ApiErrorParser.desdeRespuesta(respuesta)));
                }
            }

            @Override
            public void onFailure(@NonNull Call<TokenRespuesta> call, @NonNull Throwable t) {
                resultado.setValue(Resource.error(ApiErrorParser.desdeExcepcion(t)));
            }
        });
    }

    /** Los errores de Firebase llegan como texto; sin red es reintentable, el resto es de credenciales. */
    private static ApiError errorDeFirebase(String mensaje) {
        ApiError.Tipo tipo = FirebaseAuthManager.MENSAJE_SIN_RED.equals(mensaje)
                ? ApiError.Tipo.SIN_RED
                : ApiError.Tipo.NO_AUTORIZADO;
        return ApiError.deMensaje(tipo, mensaje);
    }
}
