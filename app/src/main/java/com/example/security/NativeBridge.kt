package com.example.security

object NativeBridge {

    private const val FALLBACK_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
    private const val FALLBACK_VERSION = "ttsstudio_jvm/1.0"

    val isNativeLoaded: Boolean = try {
        System.loadLibrary("ttsstudio_native")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    private external fun nativeGetDefaultApiBaseUrl(): String
    private external fun nativeGetLibraryVersion(): String

    fun getDefaultApiBaseUrl(): String {
        return if (isNativeLoaded) {
            runCatching { nativeGetDefaultApiBaseUrl() }.getOrDefault(FALLBACK_BASE_URL)
        } else {
            FALLBACK_BASE_URL
        }
    }

    fun getLibraryVersion(): String {
        return if (isNativeLoaded) {
            runCatching { nativeGetLibraryVersion() }.getOrDefault(FALLBACK_VERSION)
        } else {
            FALLBACK_VERSION
        }
    }
}
