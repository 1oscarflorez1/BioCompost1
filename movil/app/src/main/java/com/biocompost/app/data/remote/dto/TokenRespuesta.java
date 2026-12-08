package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Respuesta de api/auth/login y api/auth/firebase: el JWT de la API y el usuario de la sesión. */
public class TokenRespuesta {

    @SerializedName("access_token")
    public String accessToken;

    @SerializedName("token_type")
    public String tokenType;

    @SerializedName("usuario")
    public UsuarioSesion usuario;

    public TokenRespuesta() {
    }
}
