package com.se114.cafeManagement.controller

import com.se114.cafeManagement.authAs

import com.jayway.jsonpath.JsonPath
import com.se114.cafeManagement.entity.Category
import jakarta.persistence.EntityManager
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
import org.springframework.test.web.servlet.put
import org.springframework.transaction.annotation.Transactional
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Transactional
class MenuControllerTests @Autowired constructor(
    private val mvc: MockMvc,
    private val entityManager: EntityManager
) {
    private lateinit var admin: com.se114.cafeManagement.entity.User
    @org.junit.jupiter.api.BeforeEach
    fun authenticate() {
        admin = com.se114.cafeManagement.entity.User("Admin", "099", "admin@demo.test", "unused", com.se114.cafeManagement.entity.UserRole.ADMIN)
        entityManager.persist(admin)
    }

    private fun categoryId(): Long {
        val category = Category("Tea")
        entityManager.persist(category)
        return category.id!!
    }

    private fun createProduct(category: Long, name: String, sortOrder: Int? = null): Int {
        val sort = sortOrder?.let { ""","sortOrder":$it""" }.orEmpty()
        val response = mvc.post("/api/products") {
            authAs(admin.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = """{"categoryId":$category,"name":"$name"$sort}"""
        }.andExpect {
            status { isCreated() }
            jsonPath("$.sortOrder") { value(sortOrder ?: 0) }
        }.andReturn().response
        return JsonPath.read<Number>(response.contentAsString, "$.id").toInt()
    }

    @Test
    fun menuHonorsSortOrderAndLegacyUpdatesKeepIt() {
        val category = categoryId()
        val first = createProduct(category, "First")
        val second = createProduct(category, "Second", 3)
        val third = createProduct(category, "Third")
        for (extra in listOf(""","sortOrder":-1""", "")) {
            mvc.put("/api/products/$second") {
            authAs(admin.id!!)
                contentType = MediaType.APPLICATION_JSON
                content = """{"categoryId":$category,"name":"Second"$extra}"""
            }.andExpect { jsonPath("$.sortOrder") { value(-1) } }
        }
        for ((path, ids) in listOf("/api/menu" to "$.products[*].id", "/api/menu/products" to "$[*].id")) {
            val response = mvc.get(path).andExpect { status { isOk() } }.andReturn().response
            assertEquals(listOf(second, first, third), JsonPath.read<List<Int>>(response.contentAsString, ids))
        }
    }

    @Test
    fun conditionalGetsTrackStockAndActiveMembership() {
        val category = categoryId()
        val id = createProduct(category, "Oolong")
        val tags = listOf("/api/menu", "/api/menu/products", "/api/menu/availability", "/api/menu/categories")
            .associateWith { path ->
                val tag = assertNotNull(mvc.get(path).andExpect { status { isOk() } }.andReturn().response.getHeader("ETag"))
                mvc.get(path) { header("If-None-Match", tag) }.andExpect {
                    status { isNotModified() }
                    content { string("") }
                }
                tag
            }

        mvc.patch("/api/products/$id/availability") {
            authAs(admin.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = """{"isAvailable":false}"""
        }.andExpect { status { isOk() } }
        val lists = mapOf("/api/menu" to "$.products", "/api/menu/products" to "$", "/api/menu/availability" to "$")
        val soldOutTags = lists.mapValues { (path, list) ->
            val idField = if (path.endsWith("/availability")) "productId" else "id"
            val response = mvc.get(path) { header("If-None-Match", tags.getValue(path)) }.andExpect {
                status { isOk() }
                jsonPath("$list[0].$idField") { value(id) }
                jsonPath("$list[0].isAvailable") { value(false) }
            }.andReturn().response
            assertNotNull(response.getHeader("ETag")).also { assertNotEquals(tags[path], it) }
        }
        mvc.put("/api/products/$id") {
            authAs(admin.id!!)
            contentType = MediaType.APPLICATION_JSON
            content = """{"categoryId":$category,"name":"Oolong","isActive":false}"""
        }.andExpect { status { isOk() } }
        for ((path, list) in lists) {
            mvc.get(path) { header("If-None-Match", soldOutTags.getValue(path)) }.andExpect {
                status { isOk() }
                jsonPath(list) { isEmpty() }
            }
        }

        val categories = mvc.get("/api/menu/categories").andReturn().response
        assertEquals(tags["/api/menu/categories"], categories.getHeader("ETag"))
    }
}
