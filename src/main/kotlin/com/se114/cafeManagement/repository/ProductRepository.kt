package com.se114.cafeManagement.repository

import com.se114.cafeManagement.dto.menu.ProductAvailability
import com.se114.cafeManagement.entity.Product
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query

interface ProductRepository : JpaRepository<Product, Long> {
    @EntityGraph(attributePaths = ["variants"])
    override fun findAll(): List<Product>

    @EntityGraph(attributePaths = ["variants"])
    fun findAllByIsActiveTrueOrderBySortOrderAscIdAsc(): List<Product>

    @Query("""
        select new com.se114.cafeManagement.dto.menu.ProductAvailability(p.id, p.isAvailable)
        from Product p where p.isActive = true order by p.id
    """)
    fun findMenuAvailability(): List<ProductAvailability>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findForUpdateById(id: Long): Product?
}
