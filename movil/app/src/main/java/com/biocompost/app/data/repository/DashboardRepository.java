package com.biocompost.app.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.biocompost.app.data.remote.ApiClient;
import com.biocompost.app.data.remote.DashboardApi;
import com.biocompost.app.data.remote.dto.DashboardDto;
import com.biocompost.app.util.Resource;

public class DashboardRepository extends BaseRepository {

    private final Context contexto;
    private final DashboardApi api;

    public DashboardRepository(Context ctx) {
        contexto = ctx.getApplicationContext();
        api = ApiClient.crear(contexto, DashboardApi.class);
    }

    /** GET api/dashboard. */
    public LiveData<Resource<DashboardDto>> obtener() {
        return ejecutar(api.obtener());
    }
}
