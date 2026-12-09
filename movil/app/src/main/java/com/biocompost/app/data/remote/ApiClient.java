package com.biocompost.app.data.remote;

import android.content.Context;
import android.util.Log;

import com.biocompost.app.BuildConfig;
import com.biocompost.app.auth.AuthInterceptor;
import com.biocompost.app.auth.SessionManager;

import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Crea (una sola vez) el cliente Retrofit que usan todos los repositorios.
 *
 * Tiempos de espera amplios porque el backend en Render (plan gratis) se "duerme"
 * y puede tardar cerca de un minuto en despertar.
 */
public final class ApiClient {

    private static final String TAG_HTTP = "BioCompostHttp";
    private static final int MAX_CARACTERES_LOGCAT = 4000;
    /** Campos JSON cuyo valor nunca debe quedar en Logcat. */
    private static final Pattern DATOS_SECRETOS =
            Pattern.compile("\"(contrasena|id_token|access_token)\"\\s*:\\s*\"[^\"]*\"");

    private static Retrofit retrofit;

    private ApiClient() {
    }

    public static synchronized Retrofit get(Context ctx) {
        if (retrofit == null) {
            Context contexto = ctx.getApplicationContext();

            OkHttpClient.Builder cliente = new OkHttpClient.Builder()
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(90, TimeUnit.SECONDS)
                    .writeTimeout(30, TimeUnit.SECONDS)
                    // Agrega "Authorization: Bearer <jwt>" y avisa cuando la sesión expira (401)
                    .addInterceptor(new AuthInterceptor(SessionManager.get(contexto)));

            if (BuildConfig.DEBUG) {
                // Solo en debug: muestra las peticiones en Logcat, ocultando el token del encabezado
                // y, dentro de los cuerpos, la contraseña y los tokens del inicio de sesión
                HttpLoggingInterceptor registro = new HttpLoggingInterceptor(ApiClient::registrarEnLogcat);
                registro.setLevel(HttpLoggingInterceptor.Level.BODY);
                registro.redactHeader("Authorization");
                cliente.addInterceptor(registro);
            }

            retrofit = new Retrofit.Builder()
                    .baseUrl(BuildConfig.BASE_URL) // termina en "/"
                    .client(cliente.build())
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }

    /** Atajo: ApiClient.crear(contexto, PilaApi.class). */
    public static <T> T crear(Context ctx, Class<T> servicio) {
        return get(ctx).create(servicio);
    }

    /**
     * Escribe una línea del registro HTTP en Logcat cambiando por "***" el valor de "contrasena",
     * "id_token" y "access_token" (los cuerpos de POST api/auth/login y api/auth/firebase).
     * Logcat corta las líneas muy largas, por eso se escribe en partes de 4000 caracteres.
     */
    private static void registrarEnLogcat(String linea) {
        String segura = DATOS_SECRETOS.matcher(linea).replaceAll("\"$1\":\"***\"");
        for (int inicio = 0; inicio < segura.length(); inicio += MAX_CARACTERES_LOGCAT) {
            Log.d(TAG_HTTP, segura.substring(inicio, Math.min(segura.length(), inicio + MAX_CARACTERES_LOGCAT)));
        }
    }
}
