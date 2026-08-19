package rra.gov.rw.audit.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotation for controller method parameters that should be resolved to the
 * current user's email address from the X-User-Email header.
 *
 * <p>Usage:
 * <pre>
 * public ResponseEntity&lt;?&gt; getSomething(@CurrentUser String userEmail) { ... }
 * </pre>
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUser {
}
