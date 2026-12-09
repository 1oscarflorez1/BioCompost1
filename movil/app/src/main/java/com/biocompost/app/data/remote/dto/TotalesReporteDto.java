package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Totales del año en el reporte mensual. */
public class TotalesReporteDto {

    @SerializedName("num_recolecciones")
    public Integer numRecolecciones;

    @SerializedName("toneladas_desviadas")
    public Double toneladasDesviadas;

    @SerializedName("toneladas_rechazadas")
    public Double toneladasRechazadas;

    @SerializedName("num_lotes")
    public Integer numLotes;

    @SerializedName("kg_abono_producido")
    public Double kgAbonoProducido;

    public TotalesReporteDto() {
    }
}
