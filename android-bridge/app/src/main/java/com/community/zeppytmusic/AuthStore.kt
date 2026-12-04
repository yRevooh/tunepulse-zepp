package com.community.zeppytmusic

import android.content.Context

object AuthStore {
    private const val PREF = "zepp_ytm_auth"
    private const val KEY_COOKIE = "cookie"

    fun saveCookie(context: Context, cookie: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COOKIE, cookie)
            .apply()
    }

    fun getCookie(context: Context): String {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_COOKIE, "")
            .orEmpty()
    }

    fun extractSapisid(cookie: String): String {
        if (cookie.isBlank()) return ""
        val parts = cookie.split(";")
        for (p in parts) {
            val trimmed = p.trim()
            if (trimmed.startsWith("SAPISID=")) {
                return trimmed.substringAfter("SAPISID=").trim()
            }
            if (trimmed.startsWith("__Secure-3PAPISID=")) {
                return trimmed.substringAfter("__Secure-3PAPISID=").trim()
            }
        }
        return ""
    }

    fun isLoggedIn(context: Context): Boolean {
        return extractSapisid(getCookie(context)).isNotEmpty()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_COOKIE)
            .apply()
    }
}
