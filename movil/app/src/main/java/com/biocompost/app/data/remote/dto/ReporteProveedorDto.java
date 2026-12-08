package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Una fila de GET api/reportes/proveedores (residuo aportado por proveedor en un rango de fechas). */
public class ReporteProveedorDto {

    @SerializedName("id_proveedor")
    public Integer idProveedor;

    @SerializedName("proveedor")
    public String proveedor;

    @SerializedName("tipo_proveedor")
    public String tipoProveedor;

    @SerializedName("municipio")
    public String municipio;

    @SerializedName("num_recolecciones")
    public Integer numRecolecciones;

    @SerializedName("kg_aprovechados")
    public Double kgAprovechados;

    @SerializedName("kg_rechazados")
    public Double kgRechazados;

    public ReporteProveedorDto() {
    }
}
