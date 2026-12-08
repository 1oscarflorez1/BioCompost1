package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Respuesta de GET api/reportes/mensual?anio=. */
public class ReporteMensualDto {

    @SerializedName("anio")
    public Integer anio;

    /** Solo los meses con movimiento, ordenados. */
    @SerializedName("meses")
    public List<ReporteMesDto> meses;

    @SerializedName("totales")
    public TotalesReporteDto totales;

    public ReporteMensualDto() {
    }
}
