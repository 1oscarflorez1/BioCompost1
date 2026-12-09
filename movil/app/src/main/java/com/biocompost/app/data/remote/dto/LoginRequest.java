package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Cuerpo de POST api/auth/login (inicio de sesión directo contra la API). */
public class LoginRequest {

    @SerializedName("correo")
    public String correo;

    @SerializedName("contrasena")
    public String contrasena;

    public LoginRequest() {
    }

    public LoginRequest(String correo, String contrasena) {
        this.correo = correo;
        this.contrasena = contrasena;
    }
}
