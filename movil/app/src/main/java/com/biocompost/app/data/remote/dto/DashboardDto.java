package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Respuesta de GET api/dashboard. */
public class DashboardDto {

    @SerializedName("indicadores")
    public IndicadoresDto indicadores;

    /** Últimos 6 meses (los meses sin movimiento llegan en cero). */
    @SerializedName("por_mes")
    public List<MesDto> porMes;

    @SerializedName("por_tipo")
    public List<PorTipoDto> porTipo;

    @SerializedName("pilas_por_fase")
    public List<FaseCantidadDto> pilasPorFase;

    /** Pilas activas con temperatura o humedad fuera de rango. */
    @SerializedName("alertas")
    public List<AlertaDto> alertas;

    /** Las 5 recolecciones más recientes. */
    @SerializedName("ultimas_recolecciones")
    public List<RecoleccionDto> ultimasRecolecciones;

    public DashboardDto() {
    }
}
