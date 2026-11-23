package com.se114.cafeManagement.service

import com.se114.cafeManagement.dto.menu.MenuSnapshot
import com.se114.cafeManagement.repository.ProductRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional

@Service
class MenuService(
    private val categories: CategoryService,
    private val products: ProductService,
    private val productRepository: ProductRepository
) {
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun snapshot() = MenuSnapshot(categories.getActiveCategories(), products.getMenuProducts())

    @Transactional(readOnly = true)
    fun availability() = productRepository.findMenuAvailability()
}
