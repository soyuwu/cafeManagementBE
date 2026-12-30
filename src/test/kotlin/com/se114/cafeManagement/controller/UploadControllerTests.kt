package com.se114.cafeManagement.controller

import com.se114.cafeManagement.authAs
import com.se114.cafeManagement.entity.User
import com.se114.cafeManagement.entity.UserRole
import com.se114.cafeManagement.service.ImageStorageClient
import com.se114.cafeManagement.service.ImageUploadService
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.multipart
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Transactional
class UploadControllerTests @Autowired constructor(
    private val mvc: MockMvc,
    private val entityManager: EntityManager,
    private val storageClient: FakeImageStorageClient
) {
    private lateinit var admin: User
    private lateinit var staff: User
    private lateinit var customer: User

    @TestConfiguration
    class Config {
        @Bean
        @Primary
        fun fakeImageStorageClient(): FakeImageStorageClient = FakeImageStorageClient()
    }

    class FakeImageStorageClient : ImageStorageClient {
        var nextUrl: String = "https://res.cloudinary.com/demo/image/upload/v1/cafe-management/products/coffee.jpg"
        var failWith: ResponseStatusException? = null
        var lastFileName: String? = null
        var lastContentType: String? = null

        override fun uploadImage(fileName: String, contentType: String, bytes: ByteArray): String {
            failWith?.let { throw it }
            lastFileName = fileName
            lastContentType = contentType
            return nextUrl
        }
    }

    @BeforeEach
    fun setUp() {
        storageClient.failWith = null
        storageClient.nextUrl = "https://res.cloudinary.com/demo/image/upload/v1/cafe-management/products/coffee.jpg"
        storageClient.lastFileName = null
        storageClient.lastContentType = null

        admin = User("Admin", "0101", "admin-upload@example.com", "unused", UserRole.ADMIN)
        staff = User("Staff", "0102", "staff-upload@example.com", "unused", UserRole.STAFF)
        customer = User("Customer", "0103", "customer-upload@example.com", "unused", UserRole.CUSTOMER)
        entityManager.persist(admin)
        entityManager.persist(staff)
        entityManager.persist(customer)
    }

    @Test
    fun adminCanUploadJpegImageAndReceiveUrl() {
        val file = MockMultipartFile("file", "latte.jpg", "image/jpeg", byteArrayOf(1, 2, 3, 4))

        mvc.multipart("/api/uploads/image") {
            authAs(admin.id!!)
            file(file)
        }.andExpect {
            status { isOk() }
            jsonPath("$.imageUrl") { value(storageClient.nextUrl) }
        }
    }

    @Test
    fun rejectEmptyFileUnsupportedTypeAndOversizedImage() {
        val empty = MockMultipartFile("file", "empty.jpg", "image/jpeg", ByteArray(0))
        mvc.multipart("/api/uploads/image") {
            authAs(admin.id!!)
            file(empty)
        }.andExpect { status { isBadRequest() } }

        val textFile = MockMultipartFile("file", "notes.txt", "text/plain", "hello".toByteArray())
        mvc.multipart("/api/uploads/image") {
            authAs(admin.id!!)
            file(textFile)
        }.andExpect { status { isBadRequest() } }

        val oversized = MockMultipartFile(
            "file",
            "big.png",
            "image/png",
            ByteArray(ImageUploadService.MAX_IMAGE_BYTES.toInt() + 1)
        )
        mvc.multipart("/api/uploads/image") {
            authAs(admin.id!!)
            file(oversized)
        }.andExpect { status { isBadRequest() } }
    }

    @Test
    fun onlyActiveAdminCanUploadImages() {
        val file = MockMultipartFile("file", "latte.png", "image/png", byteArrayOf(1, 2, 3))

        mvc.multipart("/api/uploads/image") {
            header("X-Cafe-Client", "android")
            file(file)
        }.andExpect { status { isUnauthorized() } }

        mvc.multipart("/api/uploads/image") {
            authAs(staff.id!!)
            file(file)
        }.andExpect { status { isForbidden() } }

        mvc.multipart("/api/uploads/image") {
            authAs(customer.id!!)
            file(file)
        }.andExpect { status { isForbidden() } }

        admin.isActive = false
        mvc.multipart("/api/uploads/image") {
            authAs(admin.id!!)
            file(file)
        }.andExpect { status { isUnauthorized() } }
    }

    @Test
    fun returnsServiceUnavailableWhenCloudinaryIsNotConfigured() {
        storageClient.failWith = ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cloudinary is not configured")
        val file = MockMultipartFile("file", "latte.webp", "image/webp", byteArrayOf(1, 2, 3))

        mvc.multipart("/api/uploads/image") {
            authAs(admin.id!!)
            file(file)
        }.andExpect { status { isServiceUnavailable() } }
    }
}
