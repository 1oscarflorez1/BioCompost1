package com.biocompost.app.auth;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import com.biocompost.app.data.remote.dto.TokenRespuesta;
import com.biocompost.app.data.remote.dto.UsuarioSesion;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;

/**
 * Guarda la sesión de la API (JWT y datos del usuario) en SharedPreferences.
 *
 * Uso: SessionManager.get(contexto).getNombre();
 * Para los permisos se compara SIEMPRE getRol() (ADMINISTRADOR / RECOLECTOR), nunca getRolNombre().
 */
public final class SessionManager {

    private static final String ARCHIVO = "biocompost_sesion";
    private static final String CLAVE_JWT = "jwt";
    private static final String CLAVE_EXPIRA = "expira_en_millis";
    private static final String CLAVE_ID_USUARIO = "id_usuario";
    private static final String CLAVE_NOMBRE = "nombre";
    private static final String CLAVE_CORREO = "correo";
    private static final String CLAVE_ROL = "rol";
    private static final String CLAVE_ROL_NOMBRE = "rol_nombre";

    /** La sesión se considera vencida un minuto antes de la hora real de expiración. */
    private static final long MARGEN_MILLIS = 60_000L;

    private static SessionManager instancia;

    private final SharedPreferences preferencias;

    private SessionManager(Context contexto) {
        preferencias = contexto.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE);
    }

    public static synchronized SessionManager get(Context ctx) {
        if (instancia == null) {
            instancia = new SessionManager(ctx.getApplicationContext());
        }
        return instancia;
    }

    /** Guarda el token y los datos del usuario que devolvió el login. */
    public void guardar(TokenRespuesta token) {
        if (token == null || token.accessToken == null) {
            return;
        }
        SharedPreferences.Editor editor = preferencias.edit();
        editor.clear(); // no mezclar datos de una sesión anterior
        editor.putString(CLAVE_JWT, token.accessToken);
        editor.putLong(CLAVE_EXPIRA, leerExpiracion(token.accessToken));

        UsuarioSesion usuario = token.usuario;
        if (usuario != null) {
            if (usuario.idUsuario != null) {
                editor.putInt(CLAVE_ID_USUARIO, usuario.idUsuario);
            }
            editor.putString(CLAVE_NOMBRE, usuario.nombre);
            editor.putString(CLAVE_CORREO, usuario.correo);
            editor.putString(CLAVE_ROL, usuario.rol);
            editor.putString(CLAVE_ROL_NOMBRE, usuario.rolNombre);
        }
        editor.apply();
    }

    public String getJwt() {
        return preferencias.getString(CLAVE_JWT, null);
    }

    /** null si no hay sesión. */
    public Integer getIdUsuario() {
        if (!preferencias.contains(CLAVE_ID_USUARIO)) {
            return null;
        }
        return preferencias.getInt(CLAVE_ID_USUARIO, 0);
    }

    public String getNombre() {
        return preferencias.getString(CLAVE_NOMBRE, null);
    }

    public String getCorreo() {
        return preferencias.getString(CLAVE_CORREO, null);
    }

    /** Código del rol: "ADMINISTRADOR" o "RECOLECTOR". */
    public String getRol() {
        return preferencias.getString(CLAVE_ROL, null);
    }

    /** Nombre visible del rol (puede cambiarlo el administrador): solo para mostrar. */
    public String getRolNombre() {
        return preferencias.getString(CLAVE_ROL_NOMBRE, null);
    }

    /** Momento (en milisegundos) en que vence el JWT; 0 si no se pudo leer. */
    public long getExpiraEnMillis() {
        return preferencias.getLong(CLAVE_EXPIRA, 0L);
    }

    public boolean esAdmin() {
        return "ADMINISTRADOR".equals(getRol());
    }

    public boolean hayJwtGuardado() {
        return getJwt() != null;
    }

    /** true si hay un JWT que todavía no vence (con un minuto de margen). */
    public boolean haySesionVigente() {
        return getJwt() != null && System.currentTimeMillis() < getExpiraEnMillis() - MARGEN_MILLIS;
    }

    public void limpiar() {
        preferencias.edit().clear().apply();
    }

    /**
     * Lee el campo "exp" (segundos) del payload del JWT y lo devuelve en milisegundos.
     * El JWT tiene tres partes separadas por puntos: cabecera.payload.firma; el payload es JSON en Base64 URL.
     * Si el token está dañado devuelve 0 (la sesión se tomará como vencida).
     */
    private static long leerExpiracion(String jwt) {
        try {
            String[] partes = jwt.split("\\.");
            if (partes.length < 2) {
                return 0L;
            }
            byte[] bytes = Base64.decode(partes[1], Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
            JSONObject payload = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
            return payload.optLong("exp", 0L) * 1000L;
        } catch (Exception e) {
            // Base64 o JSON inválidos: token corrupto
            return 0L;
        }
    }
}
