package com.rra.auth.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Resolves an authenticated user (from the JWT) into a controller parameter,
 * e.g. {@code user(@CurrentUser User user)}. Resolves to {@code null} when the
 * caller is anonymous.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUser {
}