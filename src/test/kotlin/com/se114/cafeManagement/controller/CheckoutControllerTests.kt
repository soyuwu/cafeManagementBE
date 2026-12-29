package com.se114.cafeManagement.controller

import com.jayway.jsonpath.JsonPath
import com.se114.cafeManagement.authAs
import com.se114.cafeManagement.entity.*
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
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
import kotlin.test.*

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Transactional
class CheckoutControllerTests @Autowired constructor(private val mvc: MockMvc, private val em: EntityManager) {
    private lateinit var staff: User
    private lateinit var product: Product
    private lateinit var variant: ProductVariant
    private lateinit var table: CafeTable

    @BeforeEach fun setup() {
        staff = User("Staff", "0111", "staff@checkout.test", "unused", UserRole.STAFF)
        val category = Category("Coffee")
        product = Product(category, "Latte")
        variant = ProductVariant(product, "M", 35000.toBigDecimal())
        table = CafeTable("T1", "Table 1")
        listOf(staff, category, product, variant, table, PaymentMethod("CASH", "Cash")).forEach(em::persist)
    }

    private fun create(atTable: Boolean = true): Long {
        val response = mvc.post("/api/staff/orders") {
            authAs(staff.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = """{"tableId":${if (atTable) table.id else "null"},"items":[{"productId":${product.id},"variantId":${variant.id},"quantity":1}]}"""
        }.andExpect { status { isCreated() } }.andReturn().response
        val id = JsonPath.read<Number>(response.contentAsString, "$.id").toLong()
        assertEquals("CF-${id.toString().padStart(6, '0')}", JsonPath.read<String>(response.contentAsString, "$.orderCode"))
        assertTrue(JsonPath.read<String>(response.contentAsString, "$.createdAt").endsWith("Z"))
        return id
    }

    private fun status(id: Long, target: String) = mvc.patch("/api/staff/orders/$id/status") {
        authAs(staff.id!!)
        contentType = MediaType.APPLICATION_JSON
        content = """{"status":"$target"}"""
    }

    private fun pay(id: Long) = mvc.post("/api/staff/orders/$id/payments") {
        authAs(staff.id!!)
        contentType = MediaType.APPLICATION_JSON
        content = """{"method":"CASH","amount":35000}"""
    }

    private fun served(id: Long) {
        listOf("PREPARING", "READY", "SERVED").forEach { status(id, it).andExpect { status { isOk() } } }
    }

    private fun tableStatus(expected: TableStatus) {
        em.flush()
        em.refresh(table)
        assertEquals(expected, table.status)
    }

    private fun queueIds(): List<Long> {
        val response = mvc.get("/api/staff/orders") { authAs(staff.id!!) }
            .andExpect { status { isOk() } }.andReturn().response
        return JsonPath.read<List<Number>>(response.contentAsString, "$[*].id").map { it.toLong() }
    }

    @Test fun servedUnpaidOrderRemainsReachableUntilPaymentClosesIt() {
        val id = create()
        served(id)
        tableStatus(TableStatus.OCCUPIED)
        assertTrue(id in queueIds())
        mvc.get("/api/staff/orders/$id") { authAs(staff.id!!) }.andExpect {
            status { isOk() }; jsonPath("$.paymentStatus") { value("UNPAID") }
        }
        pay(id).andExpect { status { isCreated() } }
        tableStatus(TableStatus.AVAILABLE)
        assertFalse(id in queueIds())
        pay(id).andExpect { status { isConflict() } }
        mvc.get("/api/staff/orders/$id/payments") { authAs(staff.id!!) }.andExpect {
            jsonPath("$.length()") { value(1) }
        }
        create() // A new customer can use the released table.
    }

    @Test fun prepaidOrderCannotBeCancelledAndKeepsTableUntilServed() {
        val id = create()
        pay(id).andExpect { status { isCreated() } }
        tableStatus(TableStatus.OCCUPIED)
        assertTrue(id in queueIds())
        status(id, "CANCELLED").andExpect { status { isConflict() } }
        mvc.get("/api/staff/orders/$id") { authAs(staff.id!!) }.andExpect {
            jsonPath("$.orderStatus") { value("PENDING") }
            jsonPath("$.paymentStatus") { value("PAID") }
        }
        served(id)
        tableStatus(TableStatus.AVAILABLE)
        assertFalse(id in queueIds())
    }

    @Test fun cancelledOrderReleasesTableAndCannotReceivePayment() {
        val id = create()
        status(id, "CANCELLED").andExpect { status { isOk() } }
        tableStatus(TableStatus.AVAILABLE)
        pay(id).andExpect { status { isConflict() } }
        assertFalse(id in queueIds())
        mvc.get("/api/staff/orders/$id/payments") { authAs(staff.id!!) }.andExpect { jsonPath("$") { isEmpty() } }
    }

    @Test fun closingOneLegacyOrderDoesNotReleaseTableWithAnotherOutstandingOrder() {
        val id = create()
        val other = Order("legacy-other", OrderSource.STAFF, createdBy = staff, table = table,
            orderStatus = OrderStatus.SERVED, totalAmount = 35000.toBigDecimal())
        em.persist(other)
        served(id)
        pay(id).andExpect { status { isCreated() } }
        tableStatus(TableStatus.OCCUPIED)
        pay(other.id!!).andExpect { status { isCreated() } }
        tableStatus(TableStatus.AVAILABLE)
    }

    @Test fun takeawayOrderCodesUseDistinctDatabaseIdentities() {
        val ids = (1..3).map { create(atTable = false) }
        assertEquals(3, ids.toSet().size)
        served(ids.first())
        pay(ids.first()).andExpect { status { isCreated() } }
    }
}
