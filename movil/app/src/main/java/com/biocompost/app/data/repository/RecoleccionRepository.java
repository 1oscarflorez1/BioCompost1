package com.biocompost.app.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.biocompost.app.data.remote.ApiClient;
import com.biocompost.app.data.remote.RecoleccionApi;
import com.biocompost.app.data.remote.dto.MensajeDto;
import com.biocompost.app.data.remote.dto.RecoleccionDto;
import com.biocompost.app.data.remote.dto.RecoleccionRequest;
import com.biocompost.app.util.Resource;

import java.util.List;

public class RecoleccionRepository extends BaseRepository {

    private final Context contexto;
    private final RecoleccionApi api;

    public RecoleccionRepository(Context ctx) {
        contexto = ctx.getApplicationContext();
        api = ApiClient.crear(contexto, RecoleccionApi.class);
    }

    /** GET api/recolecciones. clasificacion e idPila son opcionales (null = sin filtro). */
    public LiveData<Resource<List<RecoleccionDto>>> listar(String clasificacion, Integer idPila) {
        return ejecutar(api.listar(clasificacion, idPila, null));
    }

    public LiveData<Resource<RecoleccionDto>> obtener(int id) {
        return ejecutar(api.obtener(id));
    }

    /** POST api/recolecciones (cualquier rol). */
    public LiveData<Resource<RecoleccionDto>> crear(RecoleccionRequest body) {
        return ejecutar(api.crear(body));
    }

    /** PUT api/recolecciones/{id} (el RECOLECTOR solo las suyas; si no, 403). */
    public LiveData<Resource<RecoleccionDto>> actualizar(int id, RecoleccionRequest body) {
        return ejecutar(api.actualizar(id, body));
    }

    /** DELETE api/recolecciones/{id} (solo ADMINISTRADOR). */
    public LiveData<Resource<MensajeDto>> eliminar(int id) {
        return ejecutar(api.eliminar(id));
    }
}
