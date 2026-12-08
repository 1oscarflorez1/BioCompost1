package com.biocompost.app.data.remote;

import com.biocompost.app.data.remote.dto.LoteDto;
import com.biocompost.app.data.remote.dto.LoteRequest;
import com.biocompost.app.data.remote.dto.TrazabilidadDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface LoteApi {

    /** Todos los filtros son opcionales (null = no se envían). */
    @GET("api/lotes")
    Call<List<LoteDto>> listar(@Query("texto") String texto,
                               @Query("estado") String estado,
                               @Query("calidad") String calidad);

    @GET("api/lotes/{id}")
    Call<LoteDto> obtener(@Path("id") int id);

    @GET("api/lotes/{id}/trazabilidad")
    Call<TrazabilidadDto> trazabilidad(@Path("id") int id);

    /** Solo ADMINISTRADOR. 409 si el código de lote ya existe; 400 si la pila no está lista. */
    @POST("api/lotes")
    Call<LoteDto> crear(@Body LoteRequest body);
}
