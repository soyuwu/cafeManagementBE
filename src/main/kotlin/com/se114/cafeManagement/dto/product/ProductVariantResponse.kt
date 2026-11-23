package com.se114.cafeManagement.dto.product

import com.se114.cafeManagement.entity.ProductVariant
import java.math.BigDecimal

data class ProductVariantResponse(
    val id: Long,
    val productId: Long,
    val size: String,
    val price: BigDecimal,
    val isActive: Boolean
) {
    companion object {
        fun from(variant: ProductVariant) = ProductVariantResponse(
            id = requireNotNull(variant.id),
            productId = requireNotNull(variant.product.id),
            size = variant.size,
            price = variant.price,
            isActive = variant.isActive
        )
    }
}
