package com.se114.cafeManagement.controller

import com.se114.cafeManagement.dto.user.LoginRequest
import com.se114.cafeManagement.dto.user.UserResponse
import com.se114.cafeManagement.service.UserService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.*
import com.se114.cafeManagement.config.SESSION_USER_ID
import com.se114.cafeManagement.dto.user.CreateUserRequest
import com.se114.cafeManagement.entity.UserRole
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus

@RestController
@RequestMapping("/api/auth")
class AuthController(private val userService: UserService) {
    @PostMapping("/login")
    fun login(@Valid @RequestBody body: LoginRequest, request: HttpServletRequest, response: HttpServletResponse): UserResponse {
        val user = userService.login(body)
        request.getSession(false)?.invalidate()
        request.getSession(true).setAttribute(SESSION_USER_ID, requireNotNull(user.id))
        response.setHeader("Cache-Control", "no-store")
        return user
    }

    @GetMapping("/me")
    fun me(@RequestAttribute("actorId") id: Long): UserResponse = userService.getUser(id)

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(request: HttpServletRequest, response: HttpServletResponse) {
        request.getSession(false)?.invalidate()
        response.setHeader("Cache-Control", "no-store")
        response.addHeader("Set-Cookie", "JSESSIONID=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict" + if (request.isSecure) "; Secure" else "")
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody body: CreateUserRequest): UserResponse =
        userService.createUser(body.copy(role = UserRole.CUSTOMER))
}
