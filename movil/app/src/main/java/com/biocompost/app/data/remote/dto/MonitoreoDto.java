package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Monitoreo (temperatura, humedad, pH) de una pila, de GET api/monitoreos. */
public class MonitoreoDto {

    @SerializedName("id_monitoreo")
    public Integer idMonitoreo;

    @SerializedName("id_pila")
    public Integer idPila;

    @SerializedName("pila")
    public String pila;

    @SerializedName("fase")
    public String fase;

    @SerializedName("id_usuario")
    public Integer idUsuario;

    @SerializedName("usuario")
    public String usuario;

    @SerializedName("fecha_monitoreo")
    public String fechaMonitoreo;

    @SerializedName("temperatura")
    public Double temperatura;

    @SerializedName("humedad")
    public Double humedad;

    /** Puede ser null. */
    @SerializedName("ph")
    public Double ph;

    /** "S" si se volteó la pila en esta visita, si no "N". */
    @SerializedName("volteo")
    public String volteo;

    @SerializedName("observaciones")
    public String observaciones;

    /** Texto de la alerta o null si el registro está en rango. */
    @SerializedName("alerta")
    public String alerta;

    public MonitoreoDto() {
    }
}
