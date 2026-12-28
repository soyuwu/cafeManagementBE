package com.se114.cafeManagement.controller

import com.se114.cafeManagement.authAs

import com.jayway.jsonpath.JsonPath
import com.se114.cafeManagement.entity.Category
import com.se114.cafeManagement.entity.Product
import com.se114.cafeManagement.entity.ProductVariant
import com.se114.cafeManagement.entity.User
import com.se114.cafeManagement.entity.UserRole
import com.se114.cafeManagement.entity.PaymentMethod
import jakarta.persistence.EntityManager
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Transactional
class TableControllerTests @Autowired constructor(
    private val mvc: MockMvc,
    private val entityManager: EntityManager
) {
    @ParameterizedTest
    @ValueSource(strings = ["SERVED", "CANCELLED"])
    fun tableIsAvailableAgainWhenItsOrderEnds(finalStatus: String) {
        val category = Category("Coffee")
        val product = Product(category, "Espresso")
        val variant = ProductVariant(product, "M", 25000.toBigDecimal())
        val staff = User("Staff", "0100", "staff@example.com", "unused", UserRole.ADMIN)
        listOf(category, product, variant, staff, PaymentMethod("CASH", "Cash")).forEach(entityManager::persist)

        val table = mvc.post("/api/tables") {
            authAs(staff.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = """{"tableCode":"T01","name":"Table 1"}"""
        }.andExpect {
            status { isCreated() }
            jsonPath("$.status") { value("AVAILABLE") }
        }.andReturn().response
        val tableId = JsonPath.read<Number>(table.contentAsString, "$.id").toInt()
        assertTableStatus(staff.id!!, tableId, "AVAILABLE")

        val order = mvc.post("/api/staff/orders") {
            authAs(staff.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = """{"tableId":$tableId,"items":[{"productId":${product.id},"variantId":${variant.id},"quantity":1}]}"""
        }.andExpect { status { isCreated() } }.andReturn().response
        val orderId = JsonPath.read<Number>(order.contentAsString, "$.id")
        assertTableStatus(staff.id!!, tableId, "OCCUPIED")

        val transitions = if (finalStatus == "SERVED") listOf("PREPARING", "READY", "SERVED") else listOf("CANCELLED")
        for (orderStatus in transitions) {
            mvc.patch("/api/staff/orders/$orderId/status") {
                authAs(staff.id!!)
                contentType = MediaType.APPLICATION_JSON
                content = """{"status":"$orderStatus"}"""
            }.andExpect { status { isOk() } }
            assertTableStatus(staff.id!!, tableId, if (orderStatus == "CANCELLED") "AVAILABLE" else "OCCUPIED")
        }
        if (finalStatus == "SERVED") {
            mvc.post("/api/staff/orders/$orderId/payments") {
                authAs(staff.id!!)
                contentType = MediaType.APPLICATION_JSON
                content = """{"method":"CASH","amount":25000}"""
            }.andExpect { status { isCreated() } }
            assertTableStatus(staff.id!!, tableId, "AVAILABLE")
        }
    }

    private fun assertTableStatus(staffId: Long, tableId: Int, expected: String) {
        entityManager.flush()
        entityManager.clear()
        mvc.get("/api/tables") { authAs(staffId) }.andExpect {
            status { isOk() }
            jsonPath("$[0].id") { value(tableId) }
            jsonPath("$[0].status") { value(expected) }
        }
        mvc.get("/api/tables/available").andExpect {
            status { isOk() }
            if (expected == "AVAILABLE") {
                jsonPath("$[0].id") { value(tableId) }
                jsonPath("$[0].status") { value(expected) }
            } else {
                jsonPath("$") { isEmpty() }
            }
        }
    }
}
