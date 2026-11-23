package com.se114.cafeManagement.controller

import com.jayway.jsonpath.JsonPath
import com.se114.cafeManagement.entity.Category
import com.se114.cafeManagement.entity.Product
import com.se114.cafeManagement.entity.User
import com.se114.cafeManagement.entity.UserRole
import jakarta.persistence.EntityManager
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Transactional
class ProductVariantControllerTests @Autowired constructor(
    private val mvc: MockMvc,
    private val entityManager: EntityManager
) {
    private lateinit var product: Product
    private lateinit var admin: User
    private val variantsUrl get() = "/api/products/${product.id}/variants"

    @BeforeEach
    fun setUp() {
        val category = Category("Coffee")
        entityManager.persist(category)
        product = Product(category, "Milk coffee")
        entityManager.persist(product)
        admin = User("Manager", "0100", "manager@example.com", "unused", UserRole.ADMIN)
        entityManager.persist(admin)
    }

    @Test
    fun createAndUpdateVariantExposeItsPriceOnTheMenu() {
        val response = postVariant("""{"size":" M ","price":35000.50}""").andExpect {
            status { isCreated() }
            jsonPath("$.productId") { value(product.id!!.toInt()) }
            jsonPath("$.size") { value("M") }
            jsonPath("$.price") { value(35000.5) }
            jsonPath("$.isActive") { value(true) }
        }.andReturn().response
        val variantId = JsonPath.read<Number>(response.contentAsString, "$.id")

        mvc.put("$variantsUrl/$variantId") {
            header("X-User-Id", admin.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = """{"size":"Large","price":40000.25}"""
        }.andExpect { status { isOk() } }
        entityManager.flush()
        entityManager.clear()

        mvc.get("/api/menu/products").andExpect {
            status { isOk() }
            jsonPath("$[0].minPrice") { value(40000.25) }
            jsonPath("$[0].variants[0].id") { value(variantId) }
            jsonPath("$[0].variants[0].size") { value("Large") }
            jsonPath("$[0].variants[0].price") { value(40000.25) }
        }
    }

    @Test
    fun deactivationKeepsVariantInManagementAndUsesOnlyActivePricesOnMenu() {
        val large = createVariant("L", 40000)
        val small = createVariant("S", 25000)
        mvc.get("/api/menu/products").andExpect { jsonPath("$[0].minPrice") { value(25000) } }
        mvc.delete("$variantsUrl/$small") { header("X-User-Id", admin.id!!) }.andExpect { status { isNoContent() } }
        entityManager.flush()
        entityManager.clear()

        mvc.get(variantsUrl).andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(2) }
            jsonPath("$[1].isActive") { value(false) }
        }
        mvc.get("/api/products").andExpect {
            jsonPath("$[0].variants.length()") { value(2) }
            jsonPath("$[0].minPrice") { value(40000.0) }
        }
        mvc.get("/api/menu/products").andExpect {
            jsonPath("$[0].variants.length()") { value(1) }
            jsonPath("$[0].variants[0].id") { value(large) }
            jsonPath("$[0].minPrice") { value(40000.0) }
        }
        mvc.delete("$variantsUrl/$large") { header("X-User-Id", admin.id!!) }.andExpect { status { isNoContent() } }
        mvc.get("/api/menu/products").andExpect {
            jsonPath("$[0].variants") { isEmpty() }
            jsonPath("$[0].minPrice") { value(nullValue()) }
        }
    }

    @Test
    fun productWithoutVariantsCanStillBeListed() {
        mvc.get(variantsUrl).andExpect {
            status { isOk() }
            jsonPath("$") { isEmpty() }
        }
        mvc.get("/api/products").andExpect {
            jsonPath("$[0].name") { value("Milk coffee") }
            jsonPath("$[0].variants") { isEmpty() }
        }
    }

    @Test
    fun rejectInvalidSizePriceAndDuplicateSizes() {
        val invalidBodies = listOf(
            """{"size":" ","price":10}""",
            """{"size":"M"}""",
            """{"size":"M","price":0}""",
            """{"size":"M","price":1.001}""",
            """{"size":"M","price":100000000000000000}"""
        )
        for (body in invalidBodies) {
            postVariant(body).andExpect { status { isBadRequest() } }
        }
        createVariant("M", 30000)
        val large = createVariant("L", 40000)
        val duplicate = """{"size":" m ","price":32000}"""
        postVariant(duplicate).andExpect { status { isConflict() } }
        mvc.put("$variantsUrl/$large") {
            header("X-User-Id", admin.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = duplicate
        }.andExpect { status { isConflict() } }
    }

    @Test
    fun rejectMissingProductAndVariantOwnedByAnotherProduct() {
        val medium = createVariant("M", 30000)
        val other = Product(product.category, "Tea")
        entityManager.persist(other)
        val otherUrl = "/api/products/${other.id}/variants/$medium"
        val body = """{"size":"M","price":20000}"""
        postVariant(body, "/api/products/0/variants").andExpect { status { isNotFound() } }
        mvc.put(otherUrl) {
            header("X-User-Id", admin.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = body
        }.andExpect { status { isNotFound() } }
        mvc.delete(otherUrl) { header("X-User-Id", admin.id!!) }.andExpect { status { isNotFound() } }
    }

    @Test
    fun onlyActiveAdminsCanChangeVariants() {
        val medium = createVariant("M", 35000)
        val body = """{"size":"S","price":20000}"""
        val customer = User("Customer", "0200", "customer@example.com", "unused")
        entityManager.persist(customer)
        postVariant(body, userId = customer.id!!).andExpect { status { isForbidden() } }
        mvc.put("$variantsUrl/$medium") {
            header("X-User-Id", customer.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = body
        }.andExpect { status { isForbidden() } }
        admin.isActive = false
        mvc.delete("$variantsUrl/$medium") { header("X-User-Id", admin.id!!) }.andExpect { status { isForbidden() } }
    }

    @Test
    fun orderKeepsItsOriginalPriceWhenVariantChanges() {
        val medium = createVariant("M", 35000)
        val order = mvc.post("/api/staff/orders") {
            header("X-User-Id", admin.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = """{"items":[{"productId":${product.id},"variantId":$medium,"quantity":2}]}"""
        }.andExpect {
            status { isCreated() }
            jsonPath("$.totalAmount") { value(70000) }
        }.andReturn().response
        val orderId = JsonPath.read<Number>(order.contentAsString, "$.id")
        mvc.put("$variantsUrl/$medium") {
            header("X-User-Id", admin.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = """{"size":"Large","price":40000}"""
        }.andExpect { status { isOk() } }
        mvc.delete("$variantsUrl/$medium") { header("X-User-Id", admin.id!!) }.andExpect { status { isNoContent() } }
        entityManager.flush()
        entityManager.clear()
        mvc.get("/api/staff/orders/$orderId") { header("X-User-Id", admin.id!!) }.andExpect {
            status { isOk() }
            jsonPath("$.items[0].unitPrice") { value(35000.0) }
            jsonPath("$.items[0].variantName") { value("M") }
            jsonPath("$.totalAmount") { value(70000.0) }
        }
    }

    private fun postVariant(body: String, url: String = variantsUrl, userId: Long = admin.id!!) = mvc.post(url) {
        header("X-User-Id", userId)
        contentType = MediaType.APPLICATION_JSON
        content = body
    }

    private fun createVariant(size: String, price: Int): Int {
        val response = postVariant("""{"size":"$size","price":$price}""")
            .andExpect { status { isCreated() } }.andReturn().response
        return JsonPath.read<Number>(response.contentAsString, "$.id").toInt()
    }
}
