package com.biocompost.app.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.biocompost.app.data.remote.ApiClient;
import com.biocompost.app.data.remote.LoteApi;
import com.biocompost.app.data.remote.dto.LoteDto;
import com.biocompost.app.data.remote.dto.LoteRequest;
import com.biocompost.app.data.remote.dto.TrazabilidadDto;
import com.biocompost.app.util.Resource;

import java.util.List;

/**
 * Lotes de abono (GET y POST api/lotes) y su trazabilidad (GET api/lotes/{id}/trazabilidad).
 * Cada método devuelve LiveData<Resource<T>>: primero LOADING y luego SUCCESS, EMPTY o ERROR.
 */
public class LoteRepository extends BaseRepository {

    private final Context contexto;
    private final LoteApi api;

    public LoteRepository(Context ctx) {
        contexto = ctx.getApplicationContext();
        api = ApiClient.crear(contexto, LoteApi.class);
    }

    /** GET api/lotes (sin filtros). */
    public LiveData<Resource<List<LoteDto>>> listar() {
        return listar(null, null, null);
    }

    /**
     * GET api/lotes con filtros opcionales (null = ese filtro no se envía):
     *
     * @param texto   busca en el código del lote o en el código de la pila de origen
     * @param estado  DISPONIBLE o DESPACHADO
     * @param calidad PREMIUM, ESTANDAR o REPROCESO
     */
    public LiveData<Resource<List<LoteDto>>> listar(String texto, String estado, String calidad) {
        return ejecutar(api.listar(texto, estado, calidad));
    }

    public LiveData<Resource<LoteDto>> obtener(int id) {
        return ejecutar(api.obtener(id));
    }

    /** GET api/lotes/{id}/trazabilidad: lote -> pila -> recolecciones -> proveedores. */
    public LiveData<Resource<TrazabilidadDto>> trazabilidad(int id) {
        return ejecutar(api.trazabilidad(id));
    }

    /** POST api/lotes (solo ADMINISTRADOR). */
    public LiveData<Resource<LoteDto>> crear(LoteRequest body) {
        return ejecutar(api.crear(body));
    }
}
