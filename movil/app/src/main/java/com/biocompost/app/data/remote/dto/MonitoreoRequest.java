package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Cuerpo de POST api/monitoreos (solo ADMINISTRADOR). Los campos null no se envían. */
public class MonitoreoRequest {

    @SerializedName("id_pila")
    public Integer idPila;

    /** "yyyy-MM-dd", no puede ser posterior a hoy. */
    @SerializedName("fecha_monitoreo")
    public String fechaMonitoreo;

    /** Grados Celsius, entre 0 y 90. */
    @SerializedName("temperatura")
    public Double temperatura;

    /** Porcentaje, entre 0 y 100. */
    @SerializedName("humedad")
    public Double humedad;

    /** Opcional, entre 0 y 14. */
    @SerializedName("ph")
    public Double ph;

    /** "S" o "N". */
    @SerializedName("volteo")
    public String volteo;

    @SerializedName("observaciones")
    public String observaciones;

    public MonitoreoRequest() {
    }
}
