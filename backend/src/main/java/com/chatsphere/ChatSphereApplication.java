package com.chatsphere;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(
        exclude = UserDetailsServiceAutoConfiguration.class
        // Phase 1 has no user store yet; Phase 2 replaces this exclusion with a DB-backed
        // UserDetailsService (and removes the generated in-memory password from the logs).
)
public class ChatSphereApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChatSphereApplication.class, args);
    }
}
