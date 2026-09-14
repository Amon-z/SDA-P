package com.schedule.assistant.sync

import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference

/**
 * 同步请求的凭证保护：服务端把我们重定向到**另一台主机**时，
 * Authorization 头不能再带过去，否则 Basic 凭证就泄露给第三方了。
 */
class WebDavRedirectSecurityTest {

    @Test
    fun `重定向到别的主机时不携带 Authorization`() {
        // 目标服务器：记录收到的 Authorization（应当为空）
        val received = AtomicReference<String?>("__未收到请求__")
        val target = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        target.createContext("/") { exchange ->
            received.set(exchange.requestHeaders.getFirst("Authorization"))
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.close()
        }
        target.start()

        // 跳板服务器：不管谁问都 302 到 localhost（与 127.0.0.1 是不同主机名）
        val jumper = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        jumper.createContext("/") { exchange ->
            exchange.responseHeaders.add("Location", "http://localhost:${target.address.port}/sync.json")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        jumper.start()

        try {
            val result = WebDavClient().download(
                "http://127.0.0.1:${jumper.address.port}/sync.json", "user", "secret"
            )
            assertTrue("跳转后应当拿到 200", result is DavResult.Ok)
            assertNull("跨主机跳转后不能再带凭证", received.get())
        } finally {
            jumper.stop(0)
            target.stop(0)
        }
    }

    @Test
    fun `同一主机换端口的跳转也不带凭证（防止凭证被导到别的服务）`() {
        val received = AtomicReference<String?>("__未收到请求__")
        val target = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        target.createContext("/") { exchange ->
            received.set(exchange.requestHeaders.getFirst("Authorization"))
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.close()
        }
        target.start()

        val jumper = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        jumper.createContext("/") { exchange ->
            // 同一个主机名、端口变了 → 属于跨来源
            exchange.responseHeaders.add("Location", "http://127.0.0.1:${target.address.port}/sync.json")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        jumper.start()

        try {
            val result = WebDavClient().download(
                "http://127.0.0.1:${jumper.address.port}/sync.json", "user", "secret"
            )
            assertTrue("跳转后应当拿到 200", result is DavResult.Ok)
            assertNull("端口变了就不再带凭证（同源判定）", received.get())
        } finally {
            jumper.stop(0)
            target.stop(0)
        }
    }
}
