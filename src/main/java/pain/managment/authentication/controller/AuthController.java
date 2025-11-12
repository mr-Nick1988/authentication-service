package pain.managment.authentication.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pain.managment.authentication.dto.*;
import pain.managment.authentication.entity.User;
import pain.managment.authentication.service.AuthService;
import pain.managment.authentication.service.JwtService;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class AuthController {
    private final AuthService authService;
    private final JwtService jwtService;
    
    @Value("${cookie.secure:false}")
    private boolean cookieSecure;
    
    @Value("${cookie.max-age.access-token:900}")
    private int accessTokenMaxAge;
    
    @Value("${cookie.max-age.refresh-token:604800}")
    private int refreshTokenMaxAge;

    //Register new user(for admin only)
    @PostMapping("/register")
    public ResponseEntity<User> register(@RequestBody @Valid RegisterRequestDTO request) {
        User user = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    //Login user - sets tokens in HttpOnly cookies
    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(
            @RequestBody @Valid LoginRequestDTO request,
            HttpServletResponse response) {
        
        // 1. Authenticate user and get user data
        LoginResponseDTO loginResponse = authService.login(request);
        
        // 2. Generate tokens
        String[] tokens = authService.generateTokens(loginResponse.getPersonId());
        String accessToken = tokens[0];
        String refreshToken = tokens[1];
        
        // 3. Set accessToken in HttpOnly cookie
        Cookie accessCookie = new Cookie("accessToken", accessToken);
        accessCookie.setHttpOnly(true);      // CRITICAL: XSS protection
        accessCookie.setSecure(cookieSecure); // true only for HTTPS (production)
        accessCookie.setPath("/");           // Available for all paths
        accessCookie.setMaxAge(accessTokenMaxAge); // 15 minutes default
        response.addCookie(accessCookie);
        
        // 4. Set refreshToken in HttpOnly cookie
        Cookie refreshCookie = new Cookie("refreshToken", refreshToken);
        refreshCookie.setHttpOnly(true);
        refreshCookie.setSecure(cookieSecure);
        refreshCookie.setPath("/api/auth/refresh"); // Available ONLY for refresh endpoint
        refreshCookie.setMaxAge(refreshTokenMaxAge); // 7 days default
        response.addCookie(refreshCookie);
        
        log.info("Cookies set for user: personId={}", loginResponse.getPersonId());
        
        // 5. Return ONLY metadata (WITHOUT tokens!)
        return ResponseEntity.ok(loginResponse);
    }

    //Validate token from cookie
    @PostMapping("/validate")
    public ResponseEntity<TokenResponseDTO> validateToken(
            @CookieValue(name = "accessToken", required = false) String accessToken) {
        
        // If no token in cookie, check body for backward compatibility
        if (accessToken == null || accessToken.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(TokenResponseDTO.builder()
                            .valid(false)
                            .message("No access token found in cookies")
                            .build());
        }
        
        TokenResponseDTO tokenResponse = authService.validateToken(accessToken);
        return ResponseEntity.ok(tokenResponse);
    }

    //Refresh token - reads from cookie, sets new accessToken in cookie
    @PostMapping("/refresh")
    public ResponseEntity<RefreshResponseDTO> refreshToken(
            @CookieValue(name = "refreshToken", required = false) String refreshToken,
            HttpServletResponse response) {
        
        // 1. Check if refreshToken exists in cookie
        if (refreshToken == null || refreshToken.isEmpty()) {
            log.warn("Refresh token not found in cookies");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(RefreshResponseDTO.builder()
                            .success(false)
                            .message("No refresh token found")
                            .build());
        }
        
        // 2. Generate new access token
        String newAccessToken = authService.refreshToken(refreshToken);
        
        // 3. Update accessToken cookie
        Cookie accessCookie = new Cookie("accessToken", newAccessToken);
        accessCookie.setHttpOnly(true);
        accessCookie.setSecure(cookieSecure);
        accessCookie.setPath("/");
        accessCookie.setMaxAge(accessTokenMaxAge);
        response.addCookie(accessCookie);
        
        log.info("Access token refreshed successfully");
        
        // 4. Return success response
        return ResponseEntity.ok(RefreshResponseDTO.builder()
                .success(true)
                .message("Token refreshed successfully")
                .build());
    }

    //Logout - clears cookies
    @PostMapping("/logout")
    public ResponseEntity<LogoutResponseDTO> logout(HttpServletResponse response) {
        
        // Delete accessToken cookie (set MaxAge = 0)
        Cookie accessCookie = new Cookie("accessToken", "");
        accessCookie.setHttpOnly(true);
        accessCookie.setPath("/");
        accessCookie.setMaxAge(0); // Deletes cookie
        response.addCookie(accessCookie);
        
        // Delete refreshToken cookie
        Cookie refreshCookie = new Cookie("refreshToken", "");
        refreshCookie.setHttpOnly(true);
        refreshCookie.setPath("/api/auth/refresh");
        refreshCookie.setMaxAge(0);
        response.addCookie(refreshCookie);
        
        log.info("User logged out, cookies cleared");
        
        return ResponseEntity.ok(LogoutResponseDTO.builder()
                .success(true)
                .message("Logged out successfully")
                .build());
    }

    //Get current user info from accessToken cookie
    @GetMapping("/me")
    public ResponseEntity<UserInfoDTO> getCurrentUser(
            @CookieValue(name = "accessToken", required = false) String accessToken) {
        
        // 1. Check if token exists
        if (accessToken == null || accessToken.isEmpty()) {
            log.warn("Access token not found in cookies");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        // 2. Validate token
        if (!jwtService.validateToken(accessToken)) {
            log.warn("Invalid or expired access token");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        // 3. Extract data from token
        String personId = jwtService.extractPersonId(accessToken);
        
        // 4. Get user from database
        User user = authService.getUserByPersonId(personId);
        
        // 5. Return user info
        return ResponseEntity.ok(UserInfoDTO.builder()
                .personId(user.getPersonId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .login(user.getLogin())
                .role(user.getRole().name())
                .temporaryCredentials(user.isTemporaryCredentials())
                .build());
    }

    //Change password
    @PostMapping("/change-password")
    public ResponseEntity<String> changePassword(@RequestBody @Valid ChangePasswordRequestDTO request) {
        authService.changePassword(request);
        return ResponseEntity.ok("Password changed successfully");
    }
}
