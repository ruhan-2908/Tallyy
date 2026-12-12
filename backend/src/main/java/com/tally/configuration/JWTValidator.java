package com.tally.configuration;

import com.tally.model.User;
import com.tally.repository.UserRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

@Component
public class JWTValidator extends OncePerRequestFilter {

    private final JWTProvider jwtProvider;
    private final UserRepository userRepository;

    public JWTValidator(JWTProvider jwtProvider, UserRepository userRepository) {
        this.jwtProvider = jwtProvider;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String jwt = request.getHeader(JWTConstants.JWT_HEADER);
        if (jwt != null) {
            try {
                Authentication authentication = jwtProvider.getAuthenticationFromToken(jwt);
                User user = userRepository.findByEmail(authentication.getName());
                if (user == null || Boolean.FALSE.equals(user.getActive())) {
                    throw new IllegalStateException("The account associated with this token is not active.");
                }
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (RuntimeException exception) {
                SecurityContextHolder.clearContext();
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired bearer token.");
                return;
            }
        }
        filterChain.doFilter(request,response);
    }
}
