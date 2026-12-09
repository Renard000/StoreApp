package com.example.store_app.models.remote

import retrofit2.http.Body
import retrofit2.http.POST

/** Contrat Retrofit : une fonction par route de authRouter. Retrofit génère l'implémentation. */
interface AuthApi {

    @POST("api/signup")
    suspend fun signUp(@Body body: SignUpRequest): SignUpResponse

    @POST("api/signin")
    suspend fun signIn(@Body body: SignInRequest): AuthResponse
}
