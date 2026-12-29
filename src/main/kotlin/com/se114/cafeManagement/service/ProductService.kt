package com.se114.cafeManagement.service

import com.se114.cafeManagement.dto.product.CreateProductRequest
import com.se114.cafeManagement.dto.product.ProductResponse
import com.se114.cafeManagement.dto.product.UpdateProductAvailabilityRequest
import com.se114.cafeManagement.dto.product.UpdateProductRequest
import com.se114.cafeManagement.entity.Product
import com.se114.cafeManagement.repository.CategoryRepository
import com.se114.cafeManagement.repository.ProductRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Instant

@Service
class ProductService(
    private val productRepository: ProductRepository,
    private val categoryRepository: CategoryRepository,
    private val adminRealtimeEvents: AdminRealtimeEventPublisher
) {
    @Transactional
    fun createProduct(request: CreateProductRequest): ProductResponse {
        val category = categoryRepository.findById(request.categoryId)
            .orElseThrow {
                ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found: ${request.categoryId}")
            }

        val product = Product(
            category = category,
            name = request.name.trim(),
            description = request.description,
            imageUrl = request.imageUrl,
            isAvailable = request.isAvailable,
            isActive = request.isActive,
            sortOrder = request.sortOrder
        )

        val response = ProductResponse.from(productRepository.save(product))
        adminRealtimeEvents.catalogChanged()
        return response
    }

    @Transactional(readOnly = true)
    fun getAllProducts(): List<ProductResponse> =
        productRepository.findAll().map(ProductResponse::from)

    @Transactional(readOnly = true)
    fun getMenuProducts(): List<ProductResponse> =
        productRepository.findAllByIsActiveTrueOrderBySortOrderAscIdAsc().map { product ->
            ProductResponse.from(product, product.variants.filter { it.isActive })
        }

    @Transactional
    fun updateProduct(id: Long, request: UpdateProductRequest): ProductResponse {
        val product = productRepository.findById(id).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found: $id") }
        val category = categoryRepository.findById(request.categoryId).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found: ${request.categoryId}") }
        request.sortOrder?.let { product.sortOrder = it }
        product.category = category; product.name = request.name.trim(); product.description = request.description; product.imageUrl = request.imageUrl
        product.isAvailable = request.isAvailable; product.isActive = request.isActive; product.updatedAt = Instant.now()
        adminRealtimeEvents.catalogChanged()
        return ProductResponse.from(product)
    }

    @Transactional
    fun updateAvailability(id: Long, request: UpdateProductAvailabilityRequest): ProductResponse {
        val product = productRepository.findById(id).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found: $id") }
        product.isAvailable = request.isAvailable; product.updatedAt = Instant.now()
        adminRealtimeEvents.catalogChanged()
        return ProductResponse.from(product)
    }
}
