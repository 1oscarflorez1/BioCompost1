package com.biocompost.app.data.remote;

import com.biocompost.app.data.remote.dto.PilaDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

/** En el móvil solo se consultan pilas (crear/editar/eliminar es del administrador en la web). */
public interface PilaApi {

    /** fase y soloActivas son opcionales (null = no se envían). */
    @GET("api/pilas")
    Call<List<PilaDto>> listar(@Query("fase") String fase, @Query("solo_activas") Boolean soloActivas);

    @GET("api/pilas/{id}")
    Call<PilaDto> obtener(@Path("id") int id);
}
