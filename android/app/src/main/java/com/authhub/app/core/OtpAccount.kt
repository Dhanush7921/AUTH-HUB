package com.authhub.app.core

import kotlinx.serialization.Serializable
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID

@Serializable
data class OtpAccount(
    val id: String = UUID.randomUUID().toString(),
    val issuer: String,
    val label: String,
    val secret: String,          // Base32, normalised (uppercase, no spaces)
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = 6,
    val period: Int = 30,
    val createdAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0,
) {
    fun code(nowMillis: Long): String = Totp.totp(Base32.decode(secret), nowMillis, period, digits, algorithm)

    fun toUri(): String {
        val enc = { s: String -> URLEncoder.encode(s, "UTF-8").replace("+", "%20") }
        val name = if (issuer.isNotBlank()) "${enc(issuer)}:${enc(label)}" else enc(label)
        return "otpauth://totp/$name?secret=$secret&issuer=${enc(issuer)}&algorithm=${algorithm.uriName}&digits=$digits&period=$period"
    }

    companion object {
        const val MAX_FIELD = 128

        /** Validates and normalises user input. Throws IllegalArgumentException with a user-readable message. */
        fun create(issuer: String, label: String, secret: String, algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
                   digits: Int = 6, period: Int = 30, id: String = UUID.randomUUID().toString()): OtpAccount {
            val i = issuer.trim()
            val l = label.trim()
            val s = secret.uppercase().filterNot { it == ' ' || it == '-' || it == '=' }
            require(l.isNotEmpty() || i.isNotEmpty()) { "Enter an account name or issuer" }
            require(i.length <= MAX_FIELD && l.length <= MAX_FIELD) { "Names must be at most $MAX_FIELD characters" }
            require(i.none { it.isISOControl() } && l.none { it.isISOControl() }) { "Names contain invalid characters" }
            val key = runCatching { Base32.decode(s) }.getOrElse { throw IllegalArgumentException("Secret is not valid Base32") }
            require(key.size >= 10) { "Secret is too short (minimum 80 bits)" }
            require(key.size <= 128) { "Secret is too long" }
            require(digits in 6..8) { "Digits must be 6, 7 or 8" }
            require(period in 10..300) { "Period must be between 10 and 300 seconds" }
            return OtpAccount(id = id, issuer = i, label = l.ifEmpty { i }, secret = s, algorithm = algorithm, digits = digits, period = period)
        }

        /** Parses otpauth://totp/... URIs (Key Uri Format). HOTP is rejected: this app is TOTP-only. */
        fun parseUri(uri: String): OtpAccount {
            val u = runCatching { java.net.URI(uri.trim()) }.getOrElse { throw IllegalArgumentException("Not a valid otpauth link") }
            require(u.scheme.equals("otpauth", true)) { "Not an otpauth link" }
            require(u.host.equals("totp", true)) { if (u.host.equals("hotp", true)) "Counter-based (HOTP) codes are not supported" else "Unsupported OTP type" }
            val path = URLDecoder.decode((u.rawPath ?: "").removePrefix("/"), "UTF-8")
            val params = (u.rawQuery ?: "").split('&').filter { it.contains('=') }.associate {
                val (k, v) = it.split('=', limit = 2)
                k.lowercase() to URLDecoder.decode(v, "UTF-8")
            }
            val labelIssuer = path.substringBefore(':', "").trim()
            val label = if (path.contains(':')) path.substringAfter(':').trim() else path.trim()
            val issuer = params["issuer"]?.trim().takeUnless { it.isNullOrEmpty() } ?: labelIssuer
            val secret = params["secret"] ?: throw IllegalArgumentException("The link has no secret")
            return create(
                issuer = issuer, label = label, secret = secret,
                algorithm = OtpAlgorithm.fromUri(params["algorithm"]),
                digits = params["digits"]?.toIntOrNull() ?: 6,
                period = params["period"]?.toIntOrNull() ?: 30,
            )
        }
    }
}
