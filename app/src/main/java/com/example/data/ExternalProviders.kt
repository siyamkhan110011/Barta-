package com.example.data

import com.example.BuildConfig
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Retrofit contract for an external Bangladesh SMS OTP gateway (e.g., GreenWeb, SSL Wireless,
 * BulkSMSBD, or your own backend edge function). No fake/simulated OTP codes are ever generated
 * inside the app when unconfigured.
 */
interface SmsOtpApi {
    @POST("otp/send")
    suspend fun sendOtp(@Body body: Map<String, String>): Map<String, String>

    @POST("otp/verify")
    suspend fun verifyOtp(@Body body: Map<String, String>): Map<String, String>
}

/**
 * Retrofit contract for a biometric face-match & liveness verification provider endpoint.
 * Temporary images are uploaded directly over TLS to the provider and never persisted in Firestore.
 */
interface FaceVerifyApi {
    @POST("verify/liveness-match")
    suspend fun submitVerification(@Body body: Map<String, String>): Map<String, String>
}

object ExternalProviderConfig {
    val smsOtpEndpoint: String get() = BuildConfig.SMS_OTP_API_URL.trim()
    val faceVerifyEndpoint: String get() = BuildConfig.FACE_VERIFY_API_URL.trim()

    val smsOtpConfigured: Boolean get() = smsOtpEndpoint.startsWith("https://")
    val faceVerifyConfigured: Boolean get() = faceVerifyEndpoint.startsWith("https://")

    const val PLATFORM_ADMIN_EMAIL = "md.siyam.khan200617@gmail.com"
}
