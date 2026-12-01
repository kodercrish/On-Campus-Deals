package com.oncampusdeals.auth.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.oncampusdeals.auth.common.ApiException;
import com.oncampusdeals.auth.dto.UserSummary;
import com.oncampusdeals.auth.service.UserService;

/** Service-to-service lookups (marketplace and chat). Not routed by the gateway. */
@RestController
public class InternalUserController {

    private static final int MAX_IDS = 100;

    private final UserService userService;

    public InternalUserController(UserService userService) {
        this.userService = userService;
    }

    /** Names for many users in one call, e.g. one page of listings. */
    @GetMapping("/internal/users")
    public List<UserSummary> users(@RequestParam List<UUID> ids) {
        if (ids.size() > MAX_IDS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TOO_MANY_IDS", "At most " + MAX_IDS + " ids per call");
        }
        return userService.summaries(ids);
    }
}
