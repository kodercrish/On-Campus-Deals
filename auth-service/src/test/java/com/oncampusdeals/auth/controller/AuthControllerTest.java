package com.oncampusdeals.auth.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.oncampusdeals.auth.config.AuthConfig;
import com.oncampusdeals.auth.dto.LoginResult;
import com.oncampusdeals.auth.dto.LoginStart;
import com.oncampusdeals.auth.dto.LoginState;
import com.oncampusdeals.auth.dto.ProviderInfo;
import com.oncampusdeals.auth.entity.User;
import com.oncampusdeals.auth.exception.AuthException;
import com.oncampusdeals.auth.security.CookieUtil;
import com.oncampusdeals.auth.service.AuthService;
import com.oncampusdeals.auth.service.UserService;

import jakarta.servlet.http.Cookie;

@WebMvcTest(AuthController.class)
@Import({ AuthConfig.class, CookieUtil.class })
class AuthControllerTest {

    private static final String APP_URL = "http://localhost:8080";   // auth.app-url default

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CookieUtil cookies;
    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private UserService userService;

    private final LoginState state = new LoginState("s1", "n1", "v1");

    @Test
    void configTellsTheLoginPageWhichButtonToShow() throws Exception {
        when(authService.providerInfo()).thenReturn(new ProviderInfo("microsoft", "Sign in with Microsoft"));

        mvc.perform(get("/api/auth/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("microsoft"))
                .andExpect(jsonPath("$.buttonLabel").value("Sign in with Microsoft"));
    }

    @Test
    void loginRedirectsToTheProviderAndRemembersTheState() throws Exception {
        when(authService.startLogin(null)).thenReturn(new LoginStart("https://idp.test/authorize?x=1", state));

        mvc.perform(get("/api/auth/login"))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, "https://idp.test/authorize?x=1"))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, startsWith("login-state=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth")));
    }

    @Test
    void loginPassesTheHintOn() throws Exception {
        when(authService.startLogin("bob@campus.dev")).thenReturn(new LoginStart("/api/auth/callback?code=bob", state));

        mvc.perform(get("/api/auth/login").param("hint", "bob@campus.dev"))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/auth/callback?code=bob"));
    }

    @Test
    void successfulCallbackSetsTheSessionCookieAndGoesToTheApp() throws Exception {
        when(authService.completeLogin("the-code", "s1", state)).thenReturn(new LoginResult("the.jwt"));
        Cookie stateCookie = new Cookie(CookieUtil.LOGIN_STATE_COOKIE, cookies.loginStateCookie(state).getValue());

        mvc.perform(get("/api/auth/callback").param("code", "the-code").param("state", "s1").cookie(stateCookie))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, APP_URL))
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.hasItems(
                                containsString("session=the.jwt"),
                                containsString("login-state=; Path=/api/auth; Max-Age=0"))));
    }

    @Test
    void failedCallbackGoesBackToTheLoginPageWithTheReason() throws Exception {
        when(authService.completeLogin("the-code", "s1", null)).thenThrow(new AuthException("LOGIN_EXPIRED"));

        mvc.perform(get("/api/auth/callback").param("code", "the-code").param("state", "s1"))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, APP_URL + "/login?error=LOGIN_EXPIRED"));
    }

    @Test
    void providerErrorOnCallbackIsAccessDenied() throws Exception {
        mvc.perform(get("/api/auth/callback").param("error", "access_denied"))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, APP_URL + "/login?error=ACCESS_DENIED"));
    }

    @Test
    void callbackWithoutCodeIsInvalid() throws Exception {
        mvc.perform(get("/api/auth/callback"))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, APP_URL + "/login?error=INVALID_CALLBACK"));
    }

    @Test
    void logoutClearsTheSessionCookie() throws Exception {
        mvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("session=;")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
    }

    @Test
    void meReturnsTheUserFromTheGatewayHeader() throws Exception {
        User user = new User("Asha", "asha@campus.edu", Instant.now());
        when(userService.getById(user.getUserId())).thenReturn(user);

        mvc.perform(get("/api/auth/me").header("X-User-Id", user.getUserId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(user.getUserId().toString()))
                .andExpect(jsonPath("$.name").value("Asha"))
                .andExpect(jsonPath("$.email").value("asha@campus.edu"))
                .andExpect(jsonPath("$.role").value("student"));
    }

    @Test
    void meWithoutTheHeaderIsUnauthenticated() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void meWithAGarbageHeaderIsUnauthenticated() throws Exception {
        mvc.perform(get("/api/auth/me").header("X-User-Id", UUID.randomUUID() + "x"))
                .andExpect(status().isUnauthorized());
    }
}
