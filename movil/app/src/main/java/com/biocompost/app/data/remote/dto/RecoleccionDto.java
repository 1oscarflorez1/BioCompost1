package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Recolección de residuo de GET api/recolecciones (y dentro del dashboard). */
public class RecoleccionDto {

    @SerializedName("id_recoleccion")
    public Integer idRecoleccion;

    @SerializedName("id_proveedor")
    public Integer idProveedor;

    @SerializedName("proveedor")
    public String proveedor;

    @SerializedName("municipio")
    public String municipio;

    /** Recolector que la registró (se usa para saber si un RECOLECTOR puede editarla). */
    @SerializedName("id_usuario")
    public Integer idUsuario;

    @SerializedName("recolector")
    public String recolector;

    /** Puede ser null si aún no se asignó a una pila. */
    @SerializedName("id_pila")
    public Integer idPila;

    @SerializedName("pila")
    public String pila;

    /** "YYYY-MM-DD". */
    @SerializedName("fecha_recoleccion")
    public String fechaRecoleccion;

    @SerializedName("peso_kg")
    public Double pesoKg;

    @SerializedName("tipo_residuo")
    public String tipoResiduo;

    /** APTO, CONDICIONADO o RECHAZADO. */
    @SerializedName("clasificacion")
    public String clasificacion;

    @SerializedName("observaciones")
    public String observaciones;

    /** Llega con hora ("YYYY-MM-DDTHH:MM:SS"). */
    @SerializedName("fecha_registro")
    public String fechaRegistro;

    public RecoleccionDto() {
    }
}
