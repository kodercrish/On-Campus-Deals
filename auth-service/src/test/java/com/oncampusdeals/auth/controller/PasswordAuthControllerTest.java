package com.oncampusdeals.auth.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.oncampusdeals.auth.common.ApiException;
import com.oncampusdeals.auth.config.AuthConfig;
import com.oncampusdeals.auth.dto.SignedIn;
import com.oncampusdeals.auth.dto.UserResponse;
import com.oncampusdeals.auth.security.CookieUtil;
import com.oncampusdeals.auth.service.PasswordAuthService;

@WebMvcTest(PasswordAuthController.class)
@Import({ AuthConfig.class, CookieUtil.class })
class PasswordAuthControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private PasswordAuthService service;

    private final UserResponse asha = new UserResponse(UUID.randomUUID(), "Asha", "asha@campus.edu", "student");

    @Test
    void registeringAnswersCreatedWithTheUserAndSetsTheSessionCookie() throws Exception {
        when(service.register("Asha", "asha@campus.edu", "a good password")).thenReturn(new SignedIn(asha, "jwt-1"));

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Asha\",\"email\":\"asha@campus.edu\",\"password\":\"a good password\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Asha"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("session=jwt-1")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")));
    }

    @Test
    void signingInSetsTheSessionCookie() throws Exception {
        when(service.signIn("asha@campus.edu", "a good password")).thenReturn(new SignedIn(asha, "jwt-2"));

        mvc.perform(post("/api/auth/signin").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@campus.edu\",\"password\":\"a good password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("asha@campus.edu"))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("session=jwt-2")));
    }

    @Test
    void aWrongPasswordIs401WithNoCookie() throws Exception {
        when(service.signIn("asha@campus.edu", "nope")).thenThrow(
                new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Wrong email or password."));

        mvc.perform(post("/api/auth/signin").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@campus.edu\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }
}
