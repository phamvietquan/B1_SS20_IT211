package com.example.B1_SS20_IT211.service;

import com.example.B1_SS20_IT211.dto.AuthResponse;
import com.example.B1_SS20_IT211.dto.LoginRequest;
import com.example.B1_SS20_IT211.entity.Employee;
import com.example.B1_SS20_IT211.entity.Token;
import com.example.B1_SS20_IT211.repository.EmployeeRepository;
import com.example.B1_SS20_IT211.repository.TokenRepository;
import com.example.B1_SS20_IT211.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private final EmployeeRepository employeeRepository;
    private final TokenRepository tokenRepository;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );

        Employee employee = employeeRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        String accessToken = jwtService.generateAccessToken(employee);
        String refreshToken = jwtService.generateRefreshToken(employee);

        // Lưu tokens vào DB
        saveEmployeeToken(employee, accessToken, "ACCESS");
        saveEmployeeToken(employee, refreshToken, "REFRESH");

        return new AuthResponse(accessToken, refreshToken);
    }

    public AuthResponse refresh(String refreshToken) {
        Token tokenInDb = tokenRepository.findByTokenValue(refreshToken)
                .orElseThrow(() -> new RuntimeException("Token not found"));

        if (tokenInDb.isExpired() || tokenInDb.isRevoked()) {
            throw new RuntimeException("Token has been revoked or expired");
        }

        String username = jwtService.extractUsername(refreshToken);
        Employee employee = employeeRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (jwtService.isTokenValid(refreshToken, employee.getUsername())) {
            String newAccessToken = jwtService.generateAccessToken(employee);
            saveEmployeeToken(employee, newAccessToken, "ACCESS");
            return new AuthResponse(newAccessToken, refreshToken);
        }
        throw new RuntimeException("Invalid Refresh Token");
    }

    private void saveEmployeeToken(Employee employee, String tokenValue, String tokenType) {
        Token token = Token.builder()
                .employee(employee)
                .tokenValue(tokenValue)
                .tokenType(tokenType)
                .expired(false)
                .revoked(false)
                .build();
        tokenRepository.save(token);
    }
}