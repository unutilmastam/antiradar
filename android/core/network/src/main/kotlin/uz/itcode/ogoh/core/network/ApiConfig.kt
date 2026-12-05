package uz.itcode.ogoh.core.network

import okhttp3.HttpUrl

/** Provided by :app (BuildConfig). */
data class ApiConfig(val baseUrl: HttpUrl, val appVersion: String, val osVersion: Int, val model: String)
