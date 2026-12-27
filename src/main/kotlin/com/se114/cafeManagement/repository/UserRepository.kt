package com.se114.cafeManagement.repository

import com.se114.cafeManagement.entity.User
import org.springframework.data.jpa.repository.JpaRepository

interface UserRepository : JpaRepository<User, Long> {
    fun existsByPhone(phone: String): Boolean
    fun findByEmail(email: String): User?
}
