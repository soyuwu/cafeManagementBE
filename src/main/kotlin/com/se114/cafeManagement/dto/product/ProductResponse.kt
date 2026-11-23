package com.se114.cafeManagement.dto.product

import com.se114.cafeManagement.entity.Product
import com.se114.cafeManagement.entity.ProductVariant
import java.math.BigDecimal
import java.time.LocalDateTime

data class ProductResponse(
    val id: Long?,
    val categoryId: Long?,
    val name: String,
    val description: String?,
    val imageUrl: String?,
    val isAvailable: Boolean,
    val isActive: Boolean,
    val sortOrder: Int,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
    val variants: List<ProductVariantResponse>
) {
    val minPrice: BigDecimal? = variants.filter { it.isActive }.minOfOrNull { it.price }

    companion object {
        fun from(product: Product, variants: List<ProductVariant> = product.variants) = ProductResponse(
            id = product.id,
            categoryId = product.category.id,
            name = product.name,
            description = product.description,
            imageUrl = product.imageUrl,
            isAvailable = product.isAvailable,
            isActive = product.isActive,
            sortOrder = product.sortOrder,
            createdAt = product.createdAt,
            updatedAt = product.updatedAt,
            variants = variants.map(ProductVariantResponse::from)
        )
    }
}
