package com.it342g02.vibecoder.edureach.data.remote

import com.it342g02.vibecoder.edureach.data.local.SessionStore
import okhttp3.Interceptor
import okhttp3.Response

/** Adds the JWT to every request, and signs the user out when the server rejects it (like api.js on web). */
class AuthInterceptor(private val session: SessionStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = session.token()
        val request = if (token != null) {
            original.newBuilder().header("Authorization", "Bearer $token").build()
        } else {
            original
        }
        val response = chain.proceed(request)
        val isAuthCall = original.url.encodedPath.contains("/api/auth/")
        if (response.code == 401 && !isAuthCall && token != null) {
            session.clear()
        }
        return response
    }
}
