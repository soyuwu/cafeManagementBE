package com.se114.cafeManagement

import com.se114.cafeManagement.config.SESSION_USER_ID
import org.springframework.mock.web.MockHttpSession
import org.springframework.test.web.servlet.MockHttpServletRequestDsl

fun MockHttpServletRequestDsl.authAs(id: Long) {
    session = MockHttpSession().apply { setAttribute(SESSION_USER_ID, id) }
    header("X-Cafe-Client", "android")
}
