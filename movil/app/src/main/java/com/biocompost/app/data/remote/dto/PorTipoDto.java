package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Toneladas aprovechadas por tipo de residuo (dashboard). */
public class PorTipoDto {

    @SerializedName("tipo_residuo")
    public String tipoResiduo;

    @SerializedName("toneladas")
    public Double toneladas;

    public PorTipoDto() {
    }
}
