package com.biocompost.app.data.remote;

import com.biocompost.app.data.remote.dto.ReporteMensualDto;
import com.biocompost.app.data.remote.dto.ReporteProveedorDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

public interface ReporteApi {

    /** anio null = año actual (lo decide el backend). */
    @GET("api/reportes/mensual")
    Call<ReporteMensualDto> mensual(@Query("anio") Integer anio);

    /** Años con información, del más reciente al más antiguo. */
    @GET("api/reportes/anios")
    Call<List<Integer>> anios();

    /** Ambas fechas son obligatorias ("yyyy-MM-dd"). */
    @GET("api/reportes/proveedores")
    Call<List<ReporteProveedorDto>> porProveedor(@Query("fecha_desde") String fechaDesde,
                                                 @Query("fecha_hasta") String fechaHasta);
}
