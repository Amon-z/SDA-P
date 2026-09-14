package com.schedule.assistant.sync

import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** WebDAV 操作结果 */
sealed interface DavResult<out T> {
    data class Ok<T>(val value: T) : DavResult<T>
    data class Failure(val message: String) : DavResult<Nothing>
}

/**
 * 极简 WebDAV 客户端（只用 OkHttp，不引第三方 WebDAV 库）。
 *
 * 之所以选 WebDAV：一套协议就能同时覆盖
 * 坚果云 / Nextcloud / 群晖 / 威联通 / 绿联 等云盘与 NAS。
 */
@Singleton
class WebDavClient @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun auth(user: String, password: String) = Credentials.basic(user, password)

    /** 连通性与账号校验：对目标地址做一次 PROPFIND */
    fun testConnection(url: String, user: String, password: String): DavResult<String> {
        if (url.isBlank()) return DavResult.Failure("请先填写服务器地址")
        val request = Request.Builder()
            .url(url)
            .header("Authorization", auth(user, password))
            .header("Depth", "0")
            .method("PROPFIND", "".toRequestBody("application/xml".toMediaType()))
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    in 200..299 -> DavResult.Ok("连接成功（${response.code}）")
                    401, 403 -> DavResult.Failure("账号或密码不正确，也可能是应用密码没设置")
                    404 -> DavResult.Failure("地址不存在，请检查服务器地址")
                    else -> DavResult.Failure("服务器返回 ${response.code}")
                }
            }
        } catch (e: Exception) {
            DavResult.Failure("连接失败：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** 下载文件；不存在返回 Ok(null) */
    fun download(url: String, user: String, password: String): DavResult<ByteArray?> {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", auth(user, password))
            .get()
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> DavResult.Ok(null)
                    response.isSuccessful -> DavResult.Ok(response.body?.bytes())
                    response.code == 401 || response.code == 403 ->
                        DavResult.Failure("账号或密码不正确")
                    else -> DavResult.Failure("下载失败：服务器返回 ${response.code}")
                }
            }
        } catch (e: Exception) {
            DavResult.Failure("下载失败：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** 上传文件（不存在则创建，父目录缺失会自动创建） */
    fun upload(url: String, user: String, password: String, bytes: ByteArray): DavResult<Unit> {
        ensureCollections(url, user, password)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", auth(user, password))
            .put(bytes.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) DavResult.Ok(Unit)
                else DavResult.Failure("上传失败：服务器返回 ${response.code}")
            }
        } catch (e: Exception) {
            DavResult.Failure("上传失败：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** 逐级 MKCOL 创建父目录（405 = 已存在，忽略） */
    private fun ensureCollections(fileUrl: String, user: String, password: String) {
        val schemeEnd = fileUrl.indexOf("://").let { if (it < 0) 0 else it + 3 }
        val segments = fileUrl.substring(schemeEnd).trimStart('/').split('/').dropLast(1)
        var current = fileUrl.substring(0, schemeEnd)
        segments.forEach { segment ->
            if (segment.isBlank()) return@forEach
            current = current.trimEnd('/') + "/" + segment
            runCatching {
                val request = Request.Builder()
                    .url(current)
                    .header("Authorization", auth(user, password))
                    .method("MKCOL", "".toRequestBody(null))
                    .build()
                client.newCall(request).execute().close()
            }
        }
    }
}
