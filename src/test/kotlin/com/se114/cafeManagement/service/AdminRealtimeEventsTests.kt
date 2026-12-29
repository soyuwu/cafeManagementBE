package com.se114.cafeManagement.service

import com.se114.cafeManagement.websocket.AdminEventsHandler
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.Mockito.verify
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

class AdminRealtimeEventsTests {
    @Test
    fun adminDataChangesBroadcastOnlyAfterCommit() {
        val handler = Mockito.mock(AdminEventsHandler::class.java)
        val listener = AdminDataChangedEventListener(handler)
        val method = AdminDataChangedEventListener::class.java.getMethod(
            "afterCommit",
            AdminDataChangedEvent::class.java
        )

        assertEquals(
            TransactionPhase.AFTER_COMMIT,
            method.getAnnotation(TransactionalEventListener::class.java).phase
        )
        listener.afterCommit(AdminDataChangedEvent(AdminDataResource.REPORTS))
        verify(handler).broadcastDataChanged("reports")
    }
}
