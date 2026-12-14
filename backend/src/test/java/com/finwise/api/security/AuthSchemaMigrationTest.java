package com.finwise.api.security;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.DriverManager;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AuthSchemaMigrationTest {
    @Test
    void preservesExistingAvatarsAndInitializesTokenVersions() throws Exception {
        UUID userId = UUID.randomUUID();
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:avatar_migration;MODE=PostgreSQL", "sa", "")) {
            try (var statement = connection.createStatement()) {
                statement.execute("CREATE TABLE app_users (id UUID PRIMARY KEY, avatar_data TEXT)");
                statement.execute("INSERT INTO app_users VALUES ('" + userId + "', 'data:image/png;base64,abc')");
            }
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/V4__auth_security_and_avatars.sql"));
            try (var statement = connection.createStatement();
                 var result = statement.executeQuery("SELECT u.token_version, a.avatar_data FROM app_users u JOIN user_avatars a ON a.user_id = u.id")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getLong(1)).isZero();
                assertThat(result.getString(2)).isEqualTo("data:image/png;base64,abc");
            }
        }
    }
}
