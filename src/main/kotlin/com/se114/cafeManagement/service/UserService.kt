package com.se114.cafeManagement.service

import com.se114.cafeManagement.dto.user.CreateUserRequest
import com.se114.cafeManagement.dto.user.UserResponse
import com.se114.cafeManagement.dto.user.LoginRequest
import com.se114.cafeManagement.entity.User
import com.se114.cafeManagement.entity.UserRole
import com.se114.cafeManagement.repository.UserRepository
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

@Service
class UserService(
    private val userRepository: UserRepository,
    private val passwordEncoder: BCryptPasswordEncoder,
    private val adminRealtimeEvents: AdminRealtimeEventPublisher
) {
    @Transactional(readOnly = true)
    fun requireActiveAdmin(id: Long) {
        val user = userRepository.findById(id).orElseThrow {
            ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: $id")
        }
        if (!user.isActive || user.role != UserRole.ADMIN) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "User is not an active admin")
        }
    }

    @Transactional
    fun createUser(request: CreateUserRequest): UserResponse {
        if (userRepository.findByEmail(request.email.trim()) != null || userRepository.existsByPhone(request.phone.trim())) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Email or phone already exists")
        }

        val user = User(
            fullName = request.fullName,
            phone = request.phone.trim(),
            email = request.email.trim(),
            passwordHash = requireNotNull(passwordEncoder.encode(request.password)) {
                "Khong the ma hoa mat khau"
            },
            role = request.role
        )

        val response = UserResponse.from(userRepository.save(user))
        if (user.role == UserRole.STAFF) adminRealtimeEvents.staffChanged()
        return response
    }

    @Transactional(readOnly = true)
    fun getUser(id: Long): UserResponse = UserResponse.from(userRepository.findById(id).orElseThrow {
        ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found")
    })

    @Transactional(readOnly = true)
    fun getAllUsers(): List<UserResponse> {
        return userRepository.findAll().map { UserResponse.from(it) }
    }

    @Transactional(readOnly = true)
    fun login(request: LoginRequest): UserResponse {
        val user = userRepository.findByEmail(request.email.trim())
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password")
        if (!user.isActive || !passwordEncoder.matches(request.password, user.passwordHash)) {
            throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password")
        }
        return UserResponse.from(user)
    }
}
