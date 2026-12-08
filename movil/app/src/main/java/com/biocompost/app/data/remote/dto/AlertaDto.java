package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Alerta de una pila activa (dashboard). */
public class AlertaDto {

    @SerializedName("id_pila")
    public Integer idPila;

    @SerializedName("codigo")
    public String codigo;

    @SerializedName("fase")
    public String fase;

    /** Fecha del último monitoreo; puede llegar con hora ("YYYY-MM-DDTHH:MM:SS") o null. */
    @SerializedName("fecha")
    public String fecha;

    /** Texto de la alerta, por ejemplo "Temperatura alta (72 °C)". */
    @SerializedName("alerta")
    public String alerta;

    public AlertaDto() {
    }
}
