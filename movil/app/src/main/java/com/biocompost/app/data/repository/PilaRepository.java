package com.biocompost.app.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.biocompost.app.data.remote.ApiClient;
import com.biocompost.app.data.remote.MonitoreoApi;
import com.biocompost.app.data.remote.PilaApi;
import com.biocompost.app.data.remote.dto.MonitoreoDto;
import com.biocompost.app.data.remote.dto.MonitoreoRequest;
import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.util.Resource;

import java.util.List;

/** Pilas de compostaje y sus monitoreos. */
public class PilaRepository extends BaseRepository {

    private final Context contexto;
    private final PilaApi pilaApi;
    private final MonitoreoApi monitoreoApi;

    public PilaRepository(Context ctx) {
        contexto = ctx.getApplicationContext();
        pilaApi = ApiClient.crear(contexto, PilaApi.class);
        monitoreoApi = ApiClient.crear(contexto, MonitoreoApi.class);
    }

    /** GET api/pilas?fase= (fase null = todas, incluidas las finalizadas). */
    public LiveData<Resource<List<PilaDto>>> listar(String fase) {
        return ejecutar(pilaApi.listar(fase, null));
    }

    /**
     * GET api/pilas?solo_activas=true: pilas que todavía reciben residuo (sin las FINALIZADAS).
     * Es la lista para el selector de pila del formulario de recolección.
     */
    public LiveData<Resource<List<PilaDto>>> listarActivas() {
        return ejecutar(pilaApi.listar(null, true));
    }

    public LiveData<Resource<PilaDto>> obtener(int id) {
        return ejecutar(pilaApi.obtener(id));
    }

    /** GET api/monitoreos?id_pila= */
    public LiveData<Resource<List<MonitoreoDto>>> listarMonitoreos(int idPila) {
        return ejecutar(monitoreoApi.listar(idPila, null));
    }

    /** POST api/monitoreos (solo ADMINISTRADOR). */
    public LiveData<Resource<MonitoreoDto>> registrarMonitoreo(MonitoreoRequest body) {
        return ejecutar(monitoreoApi.crear(body));
    }
}
