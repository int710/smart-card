package com.example.kiosksmc.core.network

import java.net.URI

object ServerAddress {
    fun normalize(input: String, allowHttp: Boolean): String {
        val uri =
            try {
                URI(input.trim())
            } catch (_: Exception) {
                throw IllegalArgumentException("Địa chỉ máy chủ không hợp lệ.")
            }
        require(uri.scheme == "https" || allowHttp && uri.scheme == "http") {
            if (allowHttp) "Dùng địa chỉ http:// hoặc https:// đầy đủ."
            else "Bản phát hành yêu cầu máy chủ HTTPS."
        }
        require(
            !uri.host.isNullOrBlank() &&
                uri.userInfo == null &&
                uri.rawQuery == null &&
                uri.fragment == null &&
                (uri.port == -1 || uri.port in 1..65535)
        ) {
            "Địa chỉ không được chứa tài khoản, tham số hoặc cổng không hợp lệ."
        }
        return uri.normalize().toASCIIString().trimEnd('/') + "/"
    }
}

/** No trust-all TLS, redirects, credential logging, global PC/SC endpoints or PIN APIs. */
