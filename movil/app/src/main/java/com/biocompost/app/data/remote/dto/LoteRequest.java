package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/**
 * Cuerpo de POST api/lotes (solo ADMINISTRADOR). La pila debe estar en MADURACION o FINALIZADA
 * (si no, 400) y el código de lote no puede repetirse (409). Los campos null no se envían.
 */
public class LoteRequest {

    @SerializedName("id_pila")
    public Integer idPila;

    /** Letras, números y guiones (ej. L-2026-005); el backend lo pasa a mayúsculas. */
    @SerializedName("codigo_lote")
    public String codigoLote;

    /** "yyyy-MM-dd", no puede ser posterior a hoy. */
    @SerializedName("fecha_produccion")
    public String fechaProduccion;

    @SerializedName("kilos_producidos")
    public Double kilosProducidos;

    @SerializedName("calidad")
    public String calidad;

    @SerializedName("estado")
    public String estado;

    @SerializedName("observaciones")
    public String observaciones;

    public LoteRequest() {
    }
}
