package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Un mes del gráfico del dashboard ("mes" con formato YYYY-MM). */
public class MesDto {

    @SerializedName("mes")
    public String mes;

    @SerializedName("toneladas_desviadas")
    public Double toneladasDesviadas;

    @SerializedName("kg_abono_producido")
    public Double kgAbonoProducido;

    public MesDto() {
    }
}
