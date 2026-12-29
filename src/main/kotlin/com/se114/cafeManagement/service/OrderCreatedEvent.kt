package com.se114.cafeManagement.service

import com.se114.cafeManagement.websocket.StaffOrderEventsHandler
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

data class OrderCreatedEvent(val orderId: Long)

@Component
class OrderCreatedEventListener(private val staffOrderEventsHandler: StaffOrderEventsHandler) {
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun afterCommit(event: OrderCreatedEvent) {
        staffOrderEventsHandler.broadcastOrderCreated(event.orderId)
    }
}
