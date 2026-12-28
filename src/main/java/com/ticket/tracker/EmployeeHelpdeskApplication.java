package com.ticket.tracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

// We authenticate with our own JWT filter, so Spring's default in-memory user is not wanted.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class EmployeeHelpdeskApplication {

    public static void main(String[] args) {
        SpringApplication.run(EmployeeHelpdeskApplication.class, args);
    }
}
