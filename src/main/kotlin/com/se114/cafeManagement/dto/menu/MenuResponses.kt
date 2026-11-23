package com.se114.cafeManagement.dto.menu

import com.se114.cafeManagement.dto.category.CategoryResponse
import com.se114.cafeManagement.dto.product.ProductResponse

data class MenuSnapshot(val categories: List<CategoryResponse>, val products: List<ProductResponse>)

data class ProductAvailability(val productId: Long, val isAvailable: Boolean)
