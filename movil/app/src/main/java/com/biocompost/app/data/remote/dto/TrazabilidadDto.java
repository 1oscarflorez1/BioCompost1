package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Respuesta de GET api/lotes/{id}/trazabilidad: lote -> pila -> recolecciones -> proveedores. */
public class TrazabilidadDto {

    @SerializedName("lote")
    public LoteDto lote;

    @SerializedName("kg_residuo_pila")
    public Double kgResiduoPila;

    @SerializedName("kg_abono_pila")
    public Double kgAbonoPila;

    /** Puede ser null si la pila no recibió residuo. */
    @SerializedName("rendimiento_pct")
    public Double rendimientoPct;

    @SerializedName("num_proveedores")
    public Integer numProveedores;

    @SerializedName("recolecciones")
    public List<TrazaRecoleccionDto> recolecciones;

    public TrazabilidadDto() {
    }
}
