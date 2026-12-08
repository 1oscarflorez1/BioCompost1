package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Pila de compostaje de GET api/pilas. */
public class PilaDto {

    @SerializedName("id_pila")
    public Integer idPila;

    @SerializedName("codigo")
    public String codigo;

    @SerializedName("ubicacion")
    public String ubicacion;

    @SerializedName("fecha_inicio")
    public String fechaInicio;

    /** Solo la tienen las pilas en fase FINALIZADA. */
    @SerializedName("fecha_fin")
    public String fechaFin;

    /** MESOFILICA, TERMOFILICA, ENFRIAMIENTO, MADURACION o FINALIZADA. */
    @SerializedName("fase")
    public String fase;

    @SerializedName("capacidad_kg")
    public Double capacidadKg;

    @SerializedName("observaciones")
    public String observaciones;

    @SerializedName("kg_recibidos")
    public Double kgRecibidos;

    @SerializedName("num_recolecciones")
    public Integer numRecolecciones;

    @SerializedName("kg_abono")
    public Double kgAbono;

    @SerializedName("dias_proceso")
    public Integer diasProceso;

    @SerializedName("ultimo_monitoreo")
    public String ultimoMonitoreo;

    @SerializedName("ultima_temperatura")
    public Double ultimaTemperatura;

    @SerializedName("ultima_humedad")
    public Double ultimaHumedad;

    /** Texto de la alerta o null si la pila está en rango. */
    @SerializedName("alerta")
    public String alerta;

    public PilaDto() {
    }

    /** Lo usa el ArrayAdapter de los selectores (dropdown) para mostrar la pila. */
    @Override
    public String toString() {
        return codigo != null ? codigo : "";
    }
}
