package com.biocompost.app.data.remote;

import com.biocompost.app.data.remote.dto.ProveedorDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

/** En el móvil solo se consultan proveedores (crear/editar/eliminar es del administrador en la web). */
public interface ProveedorApi {

    /** activo: "S", "N" o null (todos). Los parámetros null no se envían. */
    @GET("api/proveedores")
    Call<List<ProveedorDto>> listar(@Query("activo") String activo);
}
