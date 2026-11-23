package com.se114.cafeManagement.repository

import com.se114.cafeManagement.entity.Product
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock

interface ProductRepository : JpaRepository<Product, Long> {
    @EntityGraph(attributePaths = ["variants"])
    override fun findAll(): List<Product>

    @EntityGraph(attributePaths = ["variants"])
    fun findAllByIsActiveTrueAndIsAvailableTrue(): List<Product>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findForUpdateById(id: Long): Product?
}
