package com.example.B1_SS20_IT211.config;

import com.example.B1_SS20_IT211.entity.Token;
import com.example.B1_SS20_IT211.repository.EmployeeRepository;
import com.example.B1_SS20_IT211.repository.TokenRepository;
import com.example.B1_SS20_IT211.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LogoutService implements LogoutHandler {

    private final TokenRepository tokenRepository;
    private final JwtService jwtService;
    private final EmployeeRepository employeeRepository;

    @Override
    public void logout(HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return;
        }

        String jwt = authHeader.substring(7);
        String username = jwtService.extractUsername(jwt);

        employeeRepository.findByUsername(username).ifPresent(employee -> {
            List<Token> validTokens = tokenRepository.findAllValidTokensByEmployee(employee.getId());

            // Using Stream API to revoke all tokens
            List<Token> revokedTokens = validTokens.stream()
                    .peek(token -> {
                        token.setExpired(true);
                        token.setRevoked(true);
                    })
                    .toList();

            tokenRepository.saveAll(revokedTokens);
            SecurityContextHolder.clearContext();
        });
    }
}