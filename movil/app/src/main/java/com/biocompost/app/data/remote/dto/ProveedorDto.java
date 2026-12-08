package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Proveedor (punto de origen del residuo) de GET api/proveedores. */
public class ProveedorDto {

    @SerializedName("id_proveedor")
    public Integer idProveedor;

    @SerializedName("nombre")
    public String nombre;

    @SerializedName("tipo_proveedor")
    public String tipoProveedor;

    @SerializedName("documento")
    public String documento;

    @SerializedName("contacto")
    public String contacto;

    @SerializedName("telefono")
    public String telefono;

    @SerializedName("direccion")
    public String direccion;

    @SerializedName("municipio")
    public String municipio;

    @SerializedName("tipo_residuo")
    public String tipoResiduo;

    /** "S" o "N". */
    @SerializedName("activo")
    public String activo;

    /** Llega con hora ("YYYY-MM-DDTHH:MM:SS"). */
    @SerializedName("fecha_registro")
    public String fechaRegistro;

    @SerializedName("num_recolecciones")
    public Integer numRecolecciones;

    @SerializedName("kg_aportados")
    public Double kgAportados;

    public ProveedorDto() {
    }

    /** Lo usa el ArrayAdapter de los selectores (dropdown) para mostrar el proveedor. */
    @Override
    public String toString() {
        return nombre != null ? nombre : "";
    }
}
