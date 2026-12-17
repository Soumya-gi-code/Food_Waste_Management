package com.lnct.food.security;

import java.io.Serializable;

/**
 * The logged-in person, stored in the HTTP session by Spring Security.
 * Controllers receive it with @AuthenticationPrincipal, so the donor / NGO id always comes from the
 * login and can never be faked in a request body.
 */
public record AppUser(Long id, Role role, String name, String email) implements Serializable {
}
