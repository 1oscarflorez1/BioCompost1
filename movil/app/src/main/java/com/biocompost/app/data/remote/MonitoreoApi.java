package com.biocompost.app.data.remote;

import com.biocompost.app.data.remote.dto.MonitoreoDto;
import com.biocompost.app.data.remote.dto.MonitoreoRequest;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface MonitoreoApi {

    /** idPila y soloAlertas son opcionales (null = no se envían). */
    @GET("api/monitoreos")
    Call<List<MonitoreoDto>> listar(@Query("id_pila") Integer idPila, @Query("solo_alertas") Boolean soloAlertas);

    /** Solo ADMINISTRADOR. Responde 201. */
    @POST("api/monitoreos")
    Call<MonitoreoDto> crear(@Body MonitoreoRequest body);
}
