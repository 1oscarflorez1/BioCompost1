package com.biocompost.app.data.remote;

import com.biocompost.app.data.remote.dto.MensajeDto;
import com.biocompost.app.data.remote.dto.RecoleccionDto;
import com.biocompost.app.data.remote.dto.RecoleccionRequest;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface RecoleccionApi {

    /** Todos los filtros son opcionales: los parámetros null no se envían. */
    @GET("api/recolecciones")
    Call<List<RecoleccionDto>> listar(@Query("clasificacion") String clasificacion,
                                      @Query("id_pila") Integer idPila,
                                      @Query("texto") String texto);

    @GET("api/recolecciones/{id}")
    Call<RecoleccionDto> obtener(@Path("id") int id);

    /** Cualquier rol. El recolector se toma del token. Responde 201. */
    @POST("api/recolecciones")
    Call<RecoleccionDto> crear(@Body RecoleccionRequest body);

    /** El RECOLECTOR solo puede editar las suyas (si no, 403). */
    @PUT("api/recolecciones/{id}")
    Call<RecoleccionDto> actualizar(@Path("id") int id, @Body RecoleccionRequest body);

    /** Solo ADMINISTRADOR. */
    @DELETE("api/recolecciones/{id}")
    Call<MensajeDto> eliminar(@Path("id") int id);
}
