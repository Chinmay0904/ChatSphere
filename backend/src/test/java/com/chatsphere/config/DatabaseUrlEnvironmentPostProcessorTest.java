package com.chatsphere.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

class DatabaseUrlEnvironmentPostProcessorTest {

    private static final String PROPERTY_SOURCE_NAME = "chatsphereDatabaseUrl";

    private final DatabaseUrlEnvironmentPostProcessor processor = new DatabaseUrlEnvironmentPostProcessor();
    private final SpringApplication application = new SpringApplication();

    /** Simulates OS environment variables, including Boot's relaxed name resolution. */
    private static ConfigurableEnvironment environmentWith(Map<String, ?> variables) {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources()
                .addFirst(new SystemEnvironmentPropertySource("testEnvironment",
                        new LinkedHashMap<>(variables)));
        return environment;
    }

    private boolean translated(ConfigurableEnvironment environment) {
        return environment.getPropertySources().contains(PROPERTY_SOURCE_NAME);
    }

    @Test
    void translatesPaaSUrlIntoJdbcCoordinates() {
        ConfigurableEnvironment environment = environmentWith(Map.of(
                "DATABASE_URL", "postgresql://demo:secret@db.internal:5433/chatsphere"));

        processor.postProcessEnvironment(environment, application);

        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://db.internal:5433/chatsphere");
        assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("demo");
        assertThat(environment.getProperty("spring.datasource.password")).isEqualTo("secret");
    }

    @Test
    void acceptsPostgresSchemeAndDefaultsToTheStandardPort() {
        ConfigurableEnvironment environment = environmentWith(Map.of(
                "DATABASE_URL", "postgres://demo:secret@db.internal/chatsphere"));

        processor.postProcessEnvironment(environment, application);

        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://db.internal:5432/chatsphere");
    }

    @Test
    void keepsQueryParameters() {
        ConfigurableEnvironment environment = environmentWith(Map.of(
                "DATABASE_URL", "postgresql://demo:secret@db.internal:5432/chatsphere?sslmode=require"));

        processor.postProcessEnvironment(environment, application);

        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://db.internal:5432/chatsphere?sslmode=require");
    }

    @Test
    void explicitSpringDatasourceUrlTakesPrecedence() {
        ConfigurableEnvironment environment = environmentWith(Map.of(
                "DATABASE_URL", "postgresql://demo:secret@db.internal:5433/chatsphere",
                "SPRING_DATASOURCE_URL", "jdbc:postgresql://explicit:6543/explicitdb"));

        processor.postProcessEnvironment(environment, application);

        assertThat(translated(environment)).isFalse();
        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://explicit:6543/explicitdb");
        assertThat(environment.getProperty("spring.datasource.username")).isNull();
        assertThat(environment.getProperty("spring.datasource.password")).isNull();
    }

    @Test
    void explicitPostgresCredentialsWinOverUrlCredentials() {
        ConfigurableEnvironment environment = environmentWith(Map.of(
                "DATABASE_URL", "postgresql://from-url:url-secret@db.internal:5432/chatsphere",
                "POSTGRES_USER", "from-env",
                "POSTGRES_PASSWORD", "env-secret"));

        processor.postProcessEnvironment(environment, application);

        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://db.internal:5432/chatsphere");
        assertThat(environment.getProperty("spring.datasource.username")).isNull();
        assertThat(environment.getProperty("spring.datasource.password")).isNull();
    }

    @Test
    void leavesEnvironmentUntouchedWithoutADatabaseUrl() {
        ConfigurableEnvironment environment = environmentWith(Map.of());

        processor.postProcessEnvironment(environment, application);

        assertThat(translated(environment)).isFalse();
        assertThat(environment.getProperty("spring.datasource.url")).isNull();
    }

    @Test
    void ignoresNonPostgresUrls() {
        ConfigurableEnvironment environment = environmentWith(Map.of(
                "DATABASE_URL", "mysql://demo:secret@db.internal:3306/chatsphere"));

        processor.postProcessEnvironment(environment, application);

        assertThat(translated(environment)).isFalse();
        assertThat(environment.getProperty("spring.datasource.url")).isNull();
    }

    @Test
    void ignoresMalformedUrls() {
        ConfigurableEnvironment environment = environmentWith(Map.of(
                "DATABASE_URL", "not a url at all"));

        processor.postProcessEnvironment(environment, application);

        assertThat(translated(environment)).isFalse();
        assertThat(environment.getProperty("spring.datasource.url")).isNull();
    }
}
