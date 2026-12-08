package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Una fila del reporte mensual ("mes" con formato YYYY-MM). */
public class ReporteMesDto {

    @SerializedName("mes")
    public String mes;

    @SerializedName("num_recolecciones")
    public Integer numRecolecciones;

    @SerializedName("kg_desviados")
    public Double kgDesviados;

    @SerializedName("kg_rechazados")
    public Double kgRechazados;

    @SerializedName("toneladas_desviadas")
    public Double toneladasDesviadas;

    @SerializedName("toneladas_rechazadas")
    public Double toneladasRechazadas;

    @SerializedName("num_lotes")
    public Integer numLotes;

    @SerializedName("kg_abono_producido")
    public Double kgAbonoProducido;

    public ReporteMesDto() {
    }
}
