package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Indicadores (KPI) del dashboard. */
public class IndicadoresDto {

    @SerializedName("toneladas_desviadas")
    public Double toneladasDesviadas;

    @SerializedName("kg_abono_producido")
    public Double kgAbonoProducido;

    @SerializedName("kg_abono_disponible")
    public Double kgAbonoDisponible;

    @SerializedName("kg_mes")
    public Double kgMes;

    @SerializedName("proveedores_activos")
    public Integer proveedoresActivos;

    @SerializedName("pilas_activas")
    public Integer pilasActivas;

    @SerializedName("recolecciones_mes")
    public Integer recoleccionesMes;

    /** Rendimiento abono/residuo en %. Puede llegar null si aún no hay pilas finalizadas. */
    @SerializedName("tasa_conversion_pct")
    public Double tasaConversionPct;

    public IndicadoresDto() {
    }
}
