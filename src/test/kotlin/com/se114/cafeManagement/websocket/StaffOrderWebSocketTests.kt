package com.se114.cafeManagement.websocket

import com.se114.cafeManagement.config.SESSION_USER_ID
import com.se114.cafeManagement.entity.User
import com.se114.cafeManagement.entity.UserRole
import com.se114.cafeManagement.repository.UserRepository
import com.se114.cafeManagement.service.OrderCreatedEvent
import com.se114.cafeManagement.service.OrderCreatedEventListener
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.Mockito.verify
import org.springframework.http.HttpStatus
import org.springframework.http.server.ServletServerHttpRequest
import org.springframework.http.server.ServletServerHttpResponse
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.mock.web.MockHttpSession
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener
import org.springframework.web.socket.handler.TextWebSocketHandler
import java.util.Optional

class StaffOrderWebSocketTests {
    @Test
    fun acceptsOnlyStaffAndAdminSessions() {
        listOf(UserRole.STAFF, UserRole.ADMIN).forEach { role ->
            val users = Mockito.mock(UserRepository::class.java)
            Mockito.`when`(users.findById(USER_ID)).thenReturn(Optional.of(user(role)))
            val response = MockHttpServletResponse()

            val accepted = interceptor(users).beforeHandshake(
                request(authenticated = true),
                ServletServerHttpResponse(response),
                TextWebSocketHandler(),
                mutableMapOf()
            )

            assertTrue(accepted)
            assertEquals(HttpStatus.OK.value(), response.status)
        }
    }

    @Test
    fun rejectsUnauthenticatedAndCustomerSessions() {
        val unauthenticatedResponse = MockHttpServletResponse()
        val unauthenticated = interceptor(Mockito.mock(UserRepository::class.java)).beforeHandshake(
            request(authenticated = false),
            ServletServerHttpResponse(unauthenticatedResponse),
            TextWebSocketHandler(),
            mutableMapOf()
        )
        assertFalse(unauthenticated)
        assertEquals(HttpStatus.UNAUTHORIZED.value(), unauthenticatedResponse.status)

        val users = Mockito.mock(UserRepository::class.java)
        Mockito.`when`(users.findById(USER_ID)).thenReturn(Optional.of(user(UserRole.CUSTOMER)))
        val customerResponse = MockHttpServletResponse()
        val customer = interceptor(users).beforeHandshake(
            request(authenticated = true),
            ServletServerHttpResponse(customerResponse),
            TextWebSocketHandler(),
            mutableMapOf()
        )
        assertFalse(customer)
        assertEquals(HttpStatus.FORBIDDEN.value(), customerResponse.status)
    }

    @Test
    fun adminEventSocketRejectsStaffSessions() {
        val users = Mockito.mock(UserRepository::class.java)
        Mockito.`when`(users.findById(USER_ID)).thenReturn(Optional.of(user(UserRole.STAFF)))
        val response = MockHttpServletResponse()

        val accepted = AdminEventsHandshakeInterceptor(users).beforeHandshake(
            request(authenticated = true),
            ServletServerHttpResponse(response),
            TextWebSocketHandler(),
            mutableMapOf()
        )

        assertFalse(accepted)
        assertEquals(HttpStatus.FORBIDDEN.value(), response.status)
    }

    @Test
    fun adminEventSocketAcceptsAdminSessions() {
        val users = Mockito.mock(UserRepository::class.java)
        Mockito.`when`(users.findById(USER_ID)).thenReturn(Optional.of(user(UserRole.ADMIN)))
        val response = MockHttpServletResponse()

        val accepted = AdminEventsHandshakeInterceptor(users).beforeHandshake(
            request(authenticated = true),
            ServletServerHttpResponse(response),
            TextWebSocketHandler(),
            mutableMapOf()
        )

        assertTrue(accepted)
        assertEquals(HttpStatus.OK.value(), response.status)
    }

    @Test
    fun invalidatesInactiveSessions() {
        val users = Mockito.mock(UserRepository::class.java)
        Mockito.`when`(users.findById(USER_ID)).thenReturn(Optional.of(user(UserRole.STAFF, active = false)))
        val servletRequest = MockHttpServletRequest()
        val session = MockHttpSession().apply {
            setAttribute(SESSION_USER_ID, USER_ID)
        }
        servletRequest.session = session
        val response = MockHttpServletResponse()

        val accepted = interceptor(users).beforeHandshake(
            ServletServerHttpRequest(servletRequest),
            ServletServerHttpResponse(response),
            TextWebSocketHandler(),
            mutableMapOf()
        )

        assertFalse(accepted)
        assertTrue(session.isInvalid)
        assertEquals(HttpStatus.UNAUTHORIZED.value(), response.status)
    }

    @Test
    fun orderCreatedListenerBroadcastsOnlyAfterCommit() {
        val handler = Mockito.mock(StaffOrderEventsHandler::class.java)
        val listener = OrderCreatedEventListener(handler)
        val method = OrderCreatedEventListener::class.java.getMethod("afterCommit", OrderCreatedEvent::class.java)

        assertEquals(
            TransactionPhase.AFTER_COMMIT,
            method.getAnnotation(TransactionalEventListener::class.java).phase
        )
        listener.afterCommit(OrderCreatedEvent(41L))
        verify(handler).broadcastOrderCreated(41L)
    }

    private fun interceptor(users: UserRepository) = StaffOrderHandshakeInterceptor(users)

    private fun request(authenticated: Boolean): ServletServerHttpRequest {
        val request = MockHttpServletRequest()
        if (authenticated) {
            request.session = MockHttpSession().apply {
                setAttribute(SESSION_USER_ID, USER_ID)
            }
        }
        return ServletServerHttpRequest(request)
    }

    private fun user(role: UserRole, active: Boolean = true) =
        User("Test User", "0900000000", "staff@example.test", "unused", role, isActive = active)

    private companion object {
        const val USER_ID = 9L
    }
}
