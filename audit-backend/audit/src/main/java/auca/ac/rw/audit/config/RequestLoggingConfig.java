package auca.ac.rw.audit.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.CommonsRequestLoggingFilter;

/**
 * Global, non-invasive HTTP request logging.
 * <p>
 * Registers a servlet-level {@link CommonsRequestLoggingFilter} bean that intercepts
 * every incoming REST request and logs the HTTP method, URL path, query string and
 * (for non-multipart bodies) the payload. No Controller/Service/Repository is touched.
 * <p>
 * NOTE: the filter logs at DEBUG level, so make sure
 * {@code logging.level.org.springframework.web.filter.CommonsRequestLoggingFilter=DEBUG}
 * is present in {@code application.properties} — otherwise nothing is printed.
 */
@Configuration
public class RequestLoggingConfig {

    @Bean
    public CommonsRequestLoggingFilter requestLoggingFilter() {
        CommonsRequestLoggingFilter filter = new CommonsRequestLoggingFilter();
        filter.setIncludeClientInfo(true);     // remote client address/port
        filter.setIncludeQueryString(true);    // ?key=value query parameters
        filter.setIncludeHeaders(false);       // never log headers (JWT Authorization would leak)
        filter.setIncludePayload(true);        // capture the request body
        filter.setMaxPayloadLength(10000);     // truncate very large bodies
        filter.setAfterMessagePrefix("REQUEST DATA : ");
        return filter;
    }
}
