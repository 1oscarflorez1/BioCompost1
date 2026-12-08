package com.biocompost.app.data.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.biocompost.app.util.ApiErrorParser;
import com.biocompost.app.util.Resource;

import java.util.Collection;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Base de todos los repositorios: ejecuta una llamada de Retrofit y entrega el resultado
 * como LiveData<Resource<T>> (LOADING -> SUCCESS / EMPTY / ERROR).
 *
 * Retrofit entrega onResponse/onFailure en el hilo principal, por eso se usa setValue.
 */
public abstract class BaseRepository {

    protected <T> LiveData<Resource<T>> ejecutar(Call<T> llamada) {
        MutableLiveData<Resource<T>> resultado = new MutableLiveData<>();
        resultado.setValue(Resource.loading());

        llamada.enqueue(new Callback<T>() {
            @Override
            public void onResponse(@NonNull Call<T> call, @NonNull Response<T> respuesta) {
                if (call.isCanceled()) {
                    return;
                }
                if (respuesta.isSuccessful()) {
                    T cuerpo = respuesta.body();
                    if (cuerpo == null || esListaVacia(cuerpo)) {
                        resultado.setValue(Resource.empty());
                    } else {
                        resultado.setValue(Resource.success(cuerpo));
                    }
                } else {
                    // 4xx / 5xx: el backend manda {"detail": "..."} en español
                    resultado.setValue(Resource.error(ApiErrorParser.desdeRespuesta(respuesta)));
                }
            }

            @Override
            public void onFailure(@NonNull Call<T> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                // Sin red, tiempo de espera agotado o JSON que no corresponde al DTO
                resultado.setValue(Resource.error(ApiErrorParser.desdeExcepcion(t)));
            }
        });
        return resultado;
    }

    private static boolean esListaVacia(Object cuerpo) {
        return cuerpo instanceof Collection && ((Collection<?>) cuerpo).isEmpty();
    }
}
