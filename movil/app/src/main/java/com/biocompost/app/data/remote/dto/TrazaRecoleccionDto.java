package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Una recolección dentro de la trazabilidad de un lote. */
public class TrazaRecoleccionDto {

    @SerializedName("id_recoleccion")
    public Integer idRecoleccion;

    /** Puede llegar con hora ("YYYY-MM-DDTHH:MM:SS"). */
    @SerializedName("fecha_recoleccion")
    public String fechaRecoleccion;

    @SerializedName("proveedor")
    public String proveedor;

    @SerializedName("municipio")
    public String municipio;

    @SerializedName("tipo_proveedor")
    public String tipoProveedor;

    @SerializedName("tipo_residuo")
    public String tipoResiduo;

    @SerializedName("peso_kg")
    public Double pesoKg;

    @SerializedName("clasificacion")
    public String clasificacion;

    public TrazaRecoleccionDto() {
    }
}
