package com.chatsphere.config;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;

/**
 * Translates the {@code DATABASE_URL} convention used by most PaaS providers
 * ({@code postgresql://user:password@host:port/database}) into the JDBC coordinates Spring
 * expects.
 *
 * <p>Runs before auto-configuration, so {@code spring.datasource.*} is populated ahead of the
 * DataSource bean. An explicit {@code SPRING_DATASOURCE_URL} always wins; local development does
 * not set {@code DATABASE_URL} at all, so nothing changes there.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final String DATABASE_URL = "DATABASE_URL";
    private static final String EXPLICIT_URL = "SPRING_DATASOURCE_URL";
    private static final String PROPERTY_SOURCE_NAME = "chatsphereDatabaseUrl";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (environment.getProperty(EXPLICIT_URL) != null) {
            return;
        }

        String databaseUrl = environment.getProperty(DATABASE_URL);
        if (databaseUrl == null || databaseUrl.isBlank()) {
            return;
        }

        Map<String, Object> properties = new LinkedHashMap<>();
        try {
            URI uri = new URI(databaseUrl.trim());
            String scheme = uri.getScheme();
            if (scheme == null || !scheme.startsWith("postgres")) {
                return;
            }

            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                return;
            }

            int port = uri.getPort() == -1 ? 5432 : uri.getPort();
            String path = uri.getPath() == null || uri.getPath().isBlank() ? "" : uri.getPath();
            String query = uri.getQuery();

            StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://").append(host).append(':').append(port)
                    .append(path);
            if (query != null && !query.isBlank()) {
                jdbcUrl.append('?').append(query);
            }
            properties.put("spring.datasource.url", jdbcUrl.toString());

            String userInfo = uri.getUserInfo();
            if (userInfo != null && !userInfo.isBlank()) {
                int separator = userInfo.indexOf(':');
                String username = separator == -1 ? userInfo : userInfo.substring(0, separator);
                String password = separator == -1 ? "" : userInfo.substring(separator + 1);
                if (environment.getProperty("POSTGRES_USER") == null) {
                    properties.put("spring.datasource.username", username);
                }
                if (environment.getProperty("POSTGRES_PASSWORD") == null) {
                    properties.put("spring.datasource.password", password);
                }
            }
        } catch (URISyntaxException | IllegalArgumentException ex) {
            // Leave the environment untouched; Spring reports the missing JDBC settings instead.
            return;
        }

        MutablePropertySources sources = environment.getPropertySources();
        sources.addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, properties));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
