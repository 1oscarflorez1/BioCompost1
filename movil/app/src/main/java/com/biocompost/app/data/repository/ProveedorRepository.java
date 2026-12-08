package com.biocompost.app.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.biocompost.app.data.remote.ApiClient;
import com.biocompost.app.data.remote.ProveedorApi;
import com.biocompost.app.data.remote.dto.ProveedorDto;
import com.biocompost.app.util.Resource;

import java.util.List;

public class ProveedorRepository extends BaseRepository {

    private final Context contexto;
    private final ProveedorApi api;

    public ProveedorRepository(Context ctx) {
        contexto = ctx.getApplicationContext();
        api = ApiClient.crear(contexto, ProveedorApi.class);
    }

    /** GET api/proveedores?activo=S (para el selector del formulario de recolección). */
    public LiveData<Resource<List<ProveedorDto>>> listarActivos() {
        return ejecutar(api.listar("S"));
    }
}
