package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/**
 * Cuerpo de POST y PUT api/recolecciones. El recolector lo toma el backend del token.
 * Reglas: si la clasificación no es APTO las observaciones son obligatorias (motivo);
 * un residuo RECHAZADO no puede llevar idPila. Los campos null no se envían (Gson los omite).
 */
public class RecoleccionRequest {

    @SerializedName("id_proveedor")
    public Integer idProveedor;

    @SerializedName("id_pila")
    public Integer idPila;

    /** "yyyy-MM-dd", no puede ser posterior a hoy. */
    @SerializedName("fecha_recoleccion")
    public String fechaRecoleccion;

    @SerializedName("peso_kg")
    public Double pesoKg;

    @SerializedName("tipo_residuo")
    public String tipoResiduo;

    @SerializedName("clasificacion")
    public String clasificacion;

    @SerializedName("observaciones")
    public String observaciones;

    public RecoleccionRequest() {
    }
}
