package com.example.B1_SS20_IT211;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class BcryptHashGenerator {
    @Test
    void generateHashes() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        System.out.println("admin123 -> " + encoder.encode("admin123"));
        System.out.println("user123 -> " + encoder.encode("user123"));
        System.out.println("manager123 -> " + encoder.encode("manager123"));
    }
}
