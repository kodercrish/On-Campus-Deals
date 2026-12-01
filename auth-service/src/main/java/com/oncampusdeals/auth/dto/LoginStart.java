package com.oncampusdeals.auth.dto;

/** Where to send the browser, and the state to remember until it returns. */
public record LoginStart(String redirectUrl, LoginState loginState) {
}
