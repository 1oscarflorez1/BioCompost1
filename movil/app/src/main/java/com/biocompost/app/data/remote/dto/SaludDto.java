package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Respuesta de GET api/salud: estado de la API y de la conexión con la base de datos. */
public class SaludDto {

    @SerializedName("api")
    public String api;

    @SerializedName("base_datos")
    public String baseDatos;

    public SaludDto() {
    }
}
