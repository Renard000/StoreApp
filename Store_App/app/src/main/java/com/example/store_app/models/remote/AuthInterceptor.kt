package com.example.store_app.models.remote

import okhttp3.Interceptor
import okhttp3.Response

/** Ajoute « Authorization: Bearer <jeton> » à chaque requête de l'API quand l'utilisateur est connecté. */
class AuthInterceptor(private val tokenProvider: () -> String?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val token = tokenProvider()
        if (token == null || request.header("Authorization") != null) return chain.proceed(request)
        return chain.proceed(request.newBuilder().header("Authorization", "Bearer $token").build())
    }
}
