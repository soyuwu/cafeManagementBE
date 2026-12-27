package com.se114.cafeManagement.config

import com.se114.cafeManagement.entity.UserRole
import com.se114.cafeManagement.repository.UserRepository
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.servlet.HandlerInterceptor
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

const val SESSION_USER_ID = "authenticatedUserId"

@Configuration
class SessionAuthConfig(private val users: UserRepository) : WebMvcConfigurer {
    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(object : HandlerInterceptor {
            override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
                val path = request.requestURI.removePrefix(request.contextPath)
                val read = request.method in setOf("GET", "HEAD", "OPTIONS")
                // Non-simple header prevents cross-origin forms from using session cookies.
                // Do not enable credentialed CORS for untrusted origins.
                if (!read && request.getHeader("X-Cafe-Client") != "android") {
                    throw ResponseStatusException(HttpStatus.FORBIDDEN, "Missing client header")
                }
                val public = (read && (path == "/api/menu" || path.startsWith("/api/menu/") || path == "/api/tables/available")) ||
                    (request.method == "POST" && path in setOf("/api/auth/login", "/api/auth/register", "/api/auth/logout"))
                if (public) return true
                response.setHeader("Cache-Control", "no-store")
                val session = request.getSession(false)
                val id = session?.getAttribute(SESSION_USER_ID) as? Long
                    ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required")
                val user = users.findById(id).orElse(null)
                if (user == null || !user.isActive) {
                    session.invalidate()
                    throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session is no longer valid")
                }
                val roles = when {
                    path == "/api/auth/me" -> UserRole.entries.toSet()
                    path == "/api/orders" || path.startsWith("/api/orders/") -> setOf(UserRole.CUSTOMER)
                    path.startsWith("/api/staff/") -> setOf(UserRole.STAFF, UserRole.ADMIN)
                    request.method == "PATCH" && Regex("/api/products/\\d+/availability").matches(path) -> setOf(UserRole.STAFF, UserRole.ADMIN)
                    read && path in setOf("/api/products", "/api/categories", "/api/tables") -> setOf(UserRole.STAFF, UserRole.ADMIN)
                    else -> setOf(UserRole.ADMIN)
                }
                if (user.role !in roles) throw ResponseStatusException(HttpStatus.FORBIDDEN, "Insufficient role")
                request.setAttribute("actorId", id)
                return true
            }
        }).addPathPatterns("/api/**")
    }
}
