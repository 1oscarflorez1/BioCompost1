package com.biocompost.app.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.biocompost.app.data.remote.ApiClient;
import com.biocompost.app.data.remote.ReporteApi;
import com.biocompost.app.data.remote.dto.ReporteMensualDto;
import com.biocompost.app.data.remote.dto.ReporteProveedorDto;
import com.biocompost.app.util.Resource;

import java.util.List;

public class ReporteRepository extends BaseRepository {

    private final Context contexto;
    private final ReporteApi api;

    public ReporteRepository(Context ctx) {
        contexto = ctx.getApplicationContext();
        api = ApiClient.crear(contexto, ReporteApi.class);
    }

    /** GET api/reportes/mensual?anio= (anio null = año actual). */
    public LiveData<Resource<ReporteMensualDto>> mensual(Integer anio) {
        return ejecutar(api.mensual(anio));
    }

    /** GET api/reportes/anios. */
    public LiveData<Resource<List<Integer>>> anios() {
        return ejecutar(api.anios());
    }

    /** GET api/reportes/proveedores (fechas "yyyy-MM-dd", ambas obligatorias). */
    public LiveData<Resource<List<ReporteProveedorDto>>> porProveedor(String fechaDesde, String fechaHasta) {
        return ejecutar(api.porProveedor(fechaDesde, fechaHasta));
    }
}
