package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Lote de abono de GET api/lotes. */
public class LoteDto {

    @SerializedName("id_lote")
    public Integer idLote;

    @SerializedName("id_pila")
    public Integer idPila;

    /** Código de la pila de la que proviene el abono. */
    @SerializedName("pila")
    public String pila;

    @SerializedName("codigo_lote")
    public String codigoLote;

    @SerializedName("fecha_produccion")
    public String fechaProduccion;

    @SerializedName("kilos_producidos")
    public Double kilosProducidos;

    /** PREMIUM, ESTANDAR o REPROCESO. */
    @SerializedName("calidad")
    public String calidad;

    /** DISPONIBLE o DESPACHADO. */
    @SerializedName("estado")
    public String estado;

    @SerializedName("observaciones")
    public String observaciones;

    public LoteDto() {
    }
}
