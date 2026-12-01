package com.oncampusdeals.auth.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.oncampusdeals.auth.dto.UserSummary;
import com.oncampusdeals.auth.security.JwtUtil;
import com.oncampusdeals.auth.service.UserService;

@WebMvcTest({ InternalUserController.class, JwksController.class })
class InternalEndpointsTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private JwtUtil jwtUtil;

    @Test
    void usersAreLookedUpInOneBatch() throws Exception {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        when(userService.summaries(List.of(a, b))).thenReturn(List.of(new UserSummary(a, "Asha"), new UserSummary(b, "Ben")));

        mvc.perform(get("/internal/users").param("ids", a + "," + b))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Asha"))
                .andExpect(jsonPath("$[1].userId").value(b.toString()))
                .andExpect(jsonPath("$[0].email").doesNotExist());
    }

    @Test
    void tooManyIdsAreRefused() throws Exception {
        String ids = IntStream.range(0, 101).mapToObj(i -> UUID.randomUUID().toString()).collect(Collectors.joining(","));

        mvc.perform(get("/internal/users").param("ids", ids))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TOO_MANY_IDS"));
    }

    @Test
    void anIdThatIsNotAUuidIsABadRequest() throws Exception {
        mvc.perform(get("/internal/users").param("ids", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void missingIdsIsABadRequest() throws Exception {
        mvc.perform(get("/internal/users")).andExpect(status().isBadRequest());
    }

    @Test
    void jwksPublishesTheKeys() throws Exception {
        when(jwtUtil.publicJwks()).thenReturn(Map.of("keys", List.of(Map.of("kty", "RSA", "kid", "k1"))));

        mvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kid").value("k1"));
    }
}
