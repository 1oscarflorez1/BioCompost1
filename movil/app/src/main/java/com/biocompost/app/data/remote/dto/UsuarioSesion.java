package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/**
 * Usuario que inició sesión (api/auth/me y dentro de TokenRespuesta).
 * Para los permisos se usa SIEMPRE "rol" (ADMINISTRADOR o RECOLECTOR); "rolNombre" es solo para mostrar.
 */
public class UsuarioSesion {

    @SerializedName("id_usuario")
    public Integer idUsuario;

    @SerializedName("nombre")
    public String nombre;

    @SerializedName("correo")
    public String correo;

    @SerializedName("rol")
    public String rol;

    @SerializedName("rol_nombre")
    public String rolNombre;

    public UsuarioSesion() {
    }
}
