package com.se114.cafeManagement.service

import com.se114.cafeManagement.dto.product.ProductVariantResponse
import com.se114.cafeManagement.dto.product.SaveProductVariantRequest
import com.se114.cafeManagement.entity.Product
import com.se114.cafeManagement.entity.ProductVariant
import com.se114.cafeManagement.repository.ProductRepository
import com.se114.cafeManagement.repository.ProductVariantRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@Service
class ProductVariantService(
    private val productRepository: ProductRepository,
    private val variantRepository: ProductVariantRepository,
    private val userService: UserService,
    private val adminRealtimeEvents: AdminRealtimeEventPublisher
) {
    @Transactional(readOnly = true)
    fun list(productId: Long): List<ProductVariantResponse> {
        val product = productRepository.findById(productId).orElseThrow { productNotFound(productId) }
        return product.variants.map(ProductVariantResponse::from)
    }

    @Transactional
    fun create(adminId: Long, productId: Long, request: SaveProductVariantRequest): ProductVariantResponse {
        userService.requireActiveAdmin(adminId)
        val product = productForUpdate(productId)
        val size = request.size.trim()
        checkSizeAvailable(product, size)
        val variant = variantRepository.save(ProductVariant(product, size, request.price, request.isActive))
        product.variants.add(variant)
        adminRealtimeEvents.catalogChanged()
        return ProductVariantResponse.from(variant)
    }

    @Transactional
    fun update(adminId: Long, productId: Long, variantId: Long, request: SaveProductVariantRequest): ProductVariantResponse {
        userService.requireActiveAdmin(adminId)
        val product = productForUpdate(productId)
        val variant = findVariant(product, variantId)
        val size = request.size.trim()
        if (size != variant.size) {
            checkSizeAvailable(product, size, variantId)
        }
        variant.size = size
        variant.price = request.price
        variant.isActive = request.isActive
        adminRealtimeEvents.catalogChanged()
        return ProductVariantResponse.from(variant)
    }

    @Transactional
    fun deactivate(adminId: Long, productId: Long, variantId: Long) {
        userService.requireActiveAdmin(adminId)
        findVariant(productForUpdate(productId), variantId).isActive = false
        adminRealtimeEvents.catalogChanged()
    }

    private fun productForUpdate(id: Long) =
        productRepository.findForUpdateById(id) ?: throw productNotFound(id)

    private fun productNotFound(id: Long) =
        ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found: $id")

    private fun findVariant(product: Product, variantId: Long) =
        product.variants.find { it.id == variantId }
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Product variant not found: $variantId")

    private fun checkSizeAvailable(product: Product, size: String, excludeId: Long? = null) {
        if (product.variants.any { it.id != excludeId && it.size.trim().equals(size, ignoreCase = true) }) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Variant size already exists: $size")
        }
    }
}
