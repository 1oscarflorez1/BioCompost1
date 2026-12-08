package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Cantidad de pilas en cada fase del compostaje (dashboard). */
public class FaseCantidadDto {

    @SerializedName("fase")
    public String fase;

    @SerializedName("cantidad")
    public Integer cantidad;

    public FaseCantidadDto() {
    }
}
