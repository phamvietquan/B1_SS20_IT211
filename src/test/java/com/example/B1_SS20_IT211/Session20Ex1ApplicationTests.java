package com.example.B1_SS20_IT211;

import com.example.B1_SS20_IT211.dto.LoginRequest;
import com.example.B1_SS20_IT211.service.AuthenticationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class Session20Ex1ApplicationTests {

    @Autowired
    private AuthenticationService authService;

    @Test
    void contextLoads() {
    }

    @Test
    void testLogin() {
        try {
            var response = authService.login(new LoginRequest("admin", "admin123"));
            System.out.println("Login success: " + response.getAccessToken());
        } catch (Exception e) {
            e.printStackTrace();
            throw e;
        }
    }
}
