package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Respuesta simple con un mensaje (por ejemplo, al eliminar una recolección). */
public class MensajeDto {

    @SerializedName("mensaje")
    public String mensaje;

    public MensajeDto() {
    }
}
