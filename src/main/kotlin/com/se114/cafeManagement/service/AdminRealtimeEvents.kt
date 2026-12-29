package com.se114.cafeManagement.service

import com.se114.cafeManagement.websocket.AdminEventsHandler
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

enum class AdminDataResource(val wireValue: String) {
    CATALOG("catalog"),
    STAFF("staff"),
    REPORTS("reports")
}

data class AdminDataChangedEvent(val resource: AdminDataResource)

@Component
class AdminRealtimeEventPublisher(private val eventPublisher: ApplicationEventPublisher) {
    fun catalogChanged() = eventPublisher.publishEvent(AdminDataChangedEvent(AdminDataResource.CATALOG))
    fun staffChanged() = eventPublisher.publishEvent(AdminDataChangedEvent(AdminDataResource.STAFF))
    fun reportsChanged() = eventPublisher.publishEvent(AdminDataChangedEvent(AdminDataResource.REPORTS))
}

@Component
class AdminDataChangedEventListener(private val adminEventsHandler: AdminEventsHandler) {
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun afterCommit(event: AdminDataChangedEvent) {
        adminEventsHandler.broadcastDataChanged(event.resource.wireValue)
    }
}
