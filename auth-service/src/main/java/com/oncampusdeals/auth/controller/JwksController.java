package com.oncampusdeals.auth.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.oncampusdeals.auth.security.JwtUtil;

/** Public key for JWT checks. Only the gateway calls this; it is not routed from outside. */
@RestController
public class JwksController {

    private final JwtUtil jwtUtil;

    public JwksController(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> jwks() {
        return jwtUtil.publicJwks();
    }
}
