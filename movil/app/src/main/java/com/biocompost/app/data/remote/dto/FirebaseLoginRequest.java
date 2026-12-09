package com.biocompost.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Cuerpo de POST api/auth/firebase: el ID token que entregó Firebase Authentication. */
public class FirebaseLoginRequest {

    @SerializedName("id_token")
    public String idToken;

    public FirebaseLoginRequest() {
    }

    public FirebaseLoginRequest(String idToken) {
        this.idToken = idToken;
    }
}
