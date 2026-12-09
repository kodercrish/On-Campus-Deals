package com.oncampusdeals.chat.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class UserHandshakeInterceptorTest {

    private final UserHandshakeInterceptor interceptor = new UserHandshakeInterceptor();
    private final Map<String, Object> attributes = new HashMap<>();
    private final MockHttpServletResponse servletResponse = new MockHttpServletResponse();

    private boolean handshake(String userIdHeader) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/ws/chats");
        if (userIdHeader != null) {
            request.addHeader("X-User-Id", userIdHeader);
        }
        return interceptor.beforeHandshake(new ServletServerHttpRequest(request),
                new ServletServerHttpResponse(servletResponse), null, attributes);
    }

    @Test
    void theUserIdFromTheGatewayIsKeptOnTheSocket() {
        UUID user = UUID.randomUUID();

        assertThat(handshake(user.toString())).isTrue();

        assertThat(attributes).containsEntry(UserHandshakeInterceptor.USER_ID, user);
    }

    @Test
    void withoutTheHeaderTheConnectionIsRefusedWith401() {
        assertThat(handshake(null)).isFalse();

        assertThat(servletResponse.getStatus()).isEqualTo(401);
        assertThat(attributes).isEmpty();
    }

    @Test
    void aHeaderThatIsNotAUserIdIsRefused() {
        assertThat(handshake("not-a-uuid")).isFalse();

        assertThat(servletResponse.getStatus()).isEqualTo(401);
    }
}
