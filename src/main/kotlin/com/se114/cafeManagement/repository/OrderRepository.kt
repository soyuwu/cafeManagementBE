package com.se114.cafeManagement.repository

import com.se114.cafeManagement.entity.Order
import com.se114.cafeManagement.entity.OrderStatus
import com.se114.cafeManagement.entity.OrderPaymentStatus
import org.springframework.data.jpa.repository.JpaRepository

interface OrderRepository : JpaRepository<Order, Long> {
    fun findAllByCustomerIdOrderByCreatedAtDesc(customerId: Long): List<Order>
    fun findAllByOrderStatusInOrderByCreatedAtAsc(statuses: Collection<OrderStatus>): List<Order>
    fun findAllByOrderStatusAndPaymentStatusOrderByCreatedAtAsc(status: OrderStatus, payment: OrderPaymentStatus): List<Order>
    fun existsByTableIdAndOrderStatusIn(tableId: Long, statuses: Collection<OrderStatus>): Boolean
    fun existsByTableIdAndOrderStatusAndPaymentStatus(tableId: Long, status: OrderStatus, payment: OrderPaymentStatus): Boolean
}
