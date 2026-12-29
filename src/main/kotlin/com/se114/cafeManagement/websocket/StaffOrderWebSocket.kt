package com.se114.cafeManagement.websocket

import com.se114.cafeManagement.config.SESSION_USER_ID
import com.se114.cafeManagement.entity.UserRole
import com.se114.cafeManagement.repository.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.http.server.ServletServerHttpRequest
import org.springframework.http.server.ServerHttpRequest
import org.springframework.http.server.ServerHttpResponse
import org.springframework.stereotype.Component
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketHandler
import org.springframework.web.socket.WebSocketSession
import org.springframework.web.socket.config.annotation.EnableWebSocket
import org.springframework.web.socket.config.annotation.WebSocketConfigurer
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry
import org.springframework.web.socket.handler.TextWebSocketHandler
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator
import org.springframework.web.socket.server.HandshakeInterceptor
import java.io.IOException
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

@Configuration
@EnableWebSocket
class CafeWebSocketConfig(
    private val staffOrderEventsHandler: StaffOrderEventsHandler,
    private val staffOrderHandshakeInterceptor: StaffOrderHandshakeInterceptor,
    private val adminEventsHandler: AdminEventsHandler,
    private val adminEventsHandshakeInterceptor: AdminEventsHandshakeInterceptor
) : WebSocketConfigurer {
    override fun registerWebSocketHandlers(registry: WebSocketHandlerRegistry) {
        registry.addHandler(staffOrderEventsHandler, "/ws/staff/orders")
            .addInterceptors(staffOrderHandshakeInterceptor)
        registry.addHandler(adminEventsHandler, "/ws/admin/events")
            .addInterceptors(adminEventsHandshakeInterceptor)
    }
}

open class RoleHandshakeInterceptor(
    private val users: UserRepository,
    private val acceptedRoles: Set<UserRole>
) : HandshakeInterceptor {
    override fun beforeHandshake(
        request: ServerHttpRequest,
        response: ServerHttpResponse,
        wsHandler: WebSocketHandler,
        attributes: MutableMap<String, Any>
    ): Boolean {
        val servletRequest = (request as? ServletServerHttpRequest)?.servletRequest
        val session = servletRequest?.getSession(false)
        val userId = session?.getAttribute(SESSION_USER_ID) as? Long
        if (userId == null) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED)
            return false
        }

        val user = users.findById(userId).orElse(null)
        if (user == null || !user.isActive) {
            session.invalidate()
            response.setStatusCode(HttpStatus.UNAUTHORIZED)
            return false
        }

        if (user.role !in acceptedRoles) {
            response.setStatusCode(HttpStatus.FORBIDDEN)
            return false
        }
        return true
    }

    override fun afterHandshake(
        request: ServerHttpRequest,
        response: ServerHttpResponse,
        wsHandler: WebSocketHandler,
        exception: Exception?
    ) = Unit
}

@Component
class StaffOrderHandshakeInterceptor(users: UserRepository) :
    RoleHandshakeInterceptor(users, setOf(UserRole.STAFF, UserRole.ADMIN))

@Component
class AdminEventsHandshakeInterceptor(users: UserRepository) :
    RoleHandshakeInterceptor(users, setOf(UserRole.ADMIN))

@Component
class StaffOrderEventsHandler : BroadcastTextWebSocketHandler() {
    fun broadcastOrderCreated(orderId: Long) {
        broadcast(
            TextMessage("""{"type":"order.created","orderId":$orderId,"occurredAt":"${Instant.now()}"}""")
        )
    }
}

@Component
class AdminEventsHandler : BroadcastTextWebSocketHandler() {
    fun broadcastDataChanged(resource: String) {
        broadcast(
            TextMessage("""{"type":"admin.data.changed","resource":"$resource","occurredAt":"${Instant.now()}"}""")
        )
    }
}

abstract class BroadcastTextWebSocketHandler : TextWebSocketHandler() {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val sessions = ConcurrentHashMap.newKeySet<ConcurrentWebSocketSessionDecorator>()

    override fun afterConnectionEstablished(session: WebSocketSession) {
        sessions += ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MILLIS, BUFFER_SIZE_LIMIT_BYTES)
    }

    override fun afterConnectionClosed(session: WebSocketSession, status: CloseStatus) {
        removeSession(session)
    }

    override fun handleTransportError(session: WebSocketSession, exception: Throwable) {
        logger.warn("Staff order WebSocket transport failed", exception)
        removeSession(session)
        if (session.isOpen) session.close(CloseStatus.SERVER_ERROR)
    }

    protected fun broadcast(message: TextMessage) {
        sessions.toList().forEach { session ->
            if (!session.isOpen) {
                sessions.remove(session)
                return@forEach
            }
            try {
                session.sendMessage(message)
            } catch (exception: IOException) {
                logger.warn("Could not send new-order event to a staff session", exception)
                sessions.remove(session)
            } catch (exception: IllegalStateException) {
                logger.warn("Staff order WebSocket session is no longer writable", exception)
                sessions.remove(session)
            }
        }
    }

    private fun removeSession(session: WebSocketSession) {
        sessions.removeIf { it.id == session.id }
    }

    private companion object {
        const val SEND_TIME_LIMIT_MILLIS = 10_000
        const val BUFFER_SIZE_LIMIT_BYTES = 512 * 1024
    }
}
