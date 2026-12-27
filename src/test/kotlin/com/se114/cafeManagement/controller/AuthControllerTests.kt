package com.se114.cafeManagement.controller

import com.jayway.jsonpath.JsonPath
import com.se114.cafeManagement.entity.*
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.transaction.annotation.Transactional
import kotlin.test.*

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Transactional
class AuthControllerTests @Autowired constructor(
    private val mvc: MockMvc, private val em: EntityManager, private val passwords: BCryptPasswordEncoder
) {
    private fun user(role: UserRole = UserRole.CUSTOMER) =
        User("Demo", role.name, "${role.name}@demo.test", passwords.encode("demo-password")!!, role).also(em::persist)

    private fun login(user: User, old: MockHttpSession? = null): MockHttpSession {
        val result = mvc.post("/api/auth/login") {
            header("X-Cafe-Client", "android")
            if (old != null) session = old
            contentType = MediaType.APPLICATION_JSON
            content = """{"email":"${user.email}","password":"demo-password"}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.id") { value(user.id!!.toInt()) }
            jsonPath("$.role") { value(user.role.name) }
            jsonPath("$.token") { doesNotExist() }
            jsonPath("$.passwordHash") { doesNotExist() }
        }.andReturn()
        return result.request.getSession(false) as MockHttpSession
    }

    @Test fun loginRotatesSessionAndLogoutRevokesIt() {
        val customer = user()
        val old = MockHttpSession()
        val current = login(customer, old)
        assertTrue(old.isInvalid)
        assertNotEquals(old.id, current.id)
        mvc.get("/api/auth/me") { session = current }.andExpect { status { isOk() } }
        mvc.post("/api/auth/logout") {
            session = current
            header("X-Cafe-Client", "android")
        }.andExpect { status { isNoContent() } }
        assertTrue(current.isInvalid)
        mvc.get("/api/auth/me") { cookie(jakarta.servlet.http.Cookie("JSESSIONID", current.id)) }
            .andExpect { status { isUnauthorized() } }
    }

    @Test fun actorHeadersCannotAuthenticateOrOverrideTheSession() {
        val customer = user()
        val admin = user(UserRole.ADMIN)
        mvc.get("/api/staff/orders") { header("X-User-Id", admin.id!!) }
            .andExpect { status { isUnauthorized() } }
        val current = login(customer)
        mvc.get("/api/auth/me") { session = current; header("X-User-Id", admin.id!!) }
            .andExpect { jsonPath("$.id") { value(customer.id!!.toInt()) } }
        mvc.get("/api/staff/orders") { session = current; header("X-User-Id", admin.id!!) }
            .andExpect { status { isForbidden() } }
        mvc.get("/api/orders/my") { session = current }.andExpect { status { isOk() } }
    }

    @Test fun invalidCredentialsAndDisabledAccountsCannotLogin() {
        val customer = user()
        for (password in listOf("wrong", "demo-password")) {
            if (password == "demo-password") customer.isActive = false
            mvc.post("/api/auth/login") {
                header("X-Cafe-Client", "android")
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"${customer.email}","password":"$password"}"""
            }.andExpect { status { isUnauthorized() } }
        }
    }

    @Test fun disabledAccountInvalidatesExistingSession() {
        val customer = user()
        val current = login(customer)
        customer.isActive = false
        mvc.get("/api/orders/my") { session = current }.andExpect { status { isUnauthorized() } }
        assertTrue(current.isInvalid)
    }

    @Test fun registrationCannotCreatePrivilegedUsersAndRequiresClientHeader() {
        val body = """{"fullName":"New","phone":"123","email":"new@demo.test","password":"demo-password","role":"ADMIN"}"""
        mvc.post("/api/auth/register") {
            contentType = MediaType.APPLICATION_JSON; content = body
        }.andExpect { status { isForbidden() } }
        mvc.post("/api/auth/register") {
            header("X-Cafe-Client", "android")
            contentType = MediaType.APPLICATION_JSON; content = body
        }.andExpect { status { isCreated() }; jsonPath("$.role") { value("CUSTOMER") } }
        mvc.post("/api/users") {
            header("X-Cafe-Client", "android")
            contentType = MediaType.APPLICATION_JSON; content = body
        }.andExpect { status { isUnauthorized() } }
    }

    @Test fun staffSessionCanReadQueueButCannotReadAdminUsers() {
        val current = login(user(UserRole.STAFF))
        mvc.get("/api/staff/orders") { session = current }.andExpect { status { isOk() } }
        mvc.get("/api/users") { session = current }.andExpect { status { isForbidden() } }
        mvc.get("/api/users") { session = login(user(UserRole.ADMIN)) }.andExpect { status { isOk() } }
    }

    @Test fun customerOrderAndStaffPaymentUseTheAuthenticatedSessionActor() {
        val customer = user()
        val staff = user(UserRole.STAFF)
        val admin = user(UserRole.ADMIN)
        val category = Category("Coffee")
        val product = Product(category, "Latte")
        val variant = ProductVariant(product, "M", 35000.toBigDecimal())
        val table = CafeTable("T1", "Table 1")
        listOf(category, product, variant, table, PaymentMethod("CASH", "Cash")).forEach(em::persist)
        val customerSession = login(customer)
        val order = mvc.post("/api/orders") {
            session = customerSession
            header("X-Cafe-Client", "android")
            header("X-User-Id", admin.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = """{"tableId":${table.id},"items":[{"productId":${product.id},"variantId":${variant.id},"quantity":1}]}"""
        }.andExpect {
            status { isCreated() }
            jsonPath("$.customerId") { value(customer.id!!.toInt()) }
        }.andReturn().response
        val orderId = JsonPath.read<Number>(order.contentAsString, "$.id")
        val staffSession = login(staff)
        mvc.post("/api/staff/orders/$orderId/payments") {
            session = staffSession
            header("X-Cafe-Client", "android")
            header("X-User-Id", admin.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = """{"method":"CASH","amount":35000}"""
        }.andExpect {
            status { isCreated() }
            jsonPath("$.confirmedBy") { value(staff.id!!.toInt()) }
        }
        mvc.get("/api/orders/$orderId") { session = customerSession }.andExpect {
            status { isOk() }
            jsonPath("$.paymentStatus") { value("PAID") }
        }
    }
}
