package com.idlix.tv.data.api

import com.idlix.tv.data.model.AuthMeResponse
import com.idlix.tv.data.model.LoginRequest
import com.idlix.tv.data.model.LogoutRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface AuthApiService {

    @GET("api/auth/me")
    suspend fun getMe(): Response<AuthMeResponse>

    @POST("api/auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<AuthMeResponse>

    @POST("api/auth/logout")
    suspend fun logout(
        @Body request: LogoutRequest = LogoutRequest()
    ): Response<Unit>
}
