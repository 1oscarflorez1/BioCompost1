package com.biocompost.app.data.remote;

import com.biocompost.app.data.remote.dto.DashboardDto;

import retrofit2.Call;
import retrofit2.http.GET;

public interface DashboardApi {

    @GET("api/dashboard")
    Call<DashboardDto> obtener();
}
