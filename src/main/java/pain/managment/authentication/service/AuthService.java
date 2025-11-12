package pain.managment.authentication.service;


import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pain.managment.authentication.dto.*;
import pain.managment.authentication.entity.User;
import pain.managment.authentication.enums.Role;
import pain.managment.authentication.exception.InvalidCredentialsException;
import pain.managment.authentication.exception.UserAlreadyExistsException;
import pain.managment.authentication.repository.UserRepository;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    //register new user
    public User register(RegisterRequestDTO registerRequestDTO) {
        log.info("Registering new user: login={}, role={}", registerRequestDTO.getLogin(), registerRequestDTO.getRole());

        //check if user already exists
        if (userRepository.existsByLogin(registerRequestDTO.getLogin())) {
            throw new UserAlreadyExistsException("User with login '" + registerRequestDTO.getLogin() + "' already exists");
        }
        if (userRepository.existsByPersonId(registerRequestDTO.getPersonId())) {
            throw new UserAlreadyExistsException("User with personId '" + registerRequestDTO.getPersonId() + "' already exists");
        }
        //create user
        User user = User.builder()
                .personId(registerRequestDTO.getPersonId())
                .firstName(registerRequestDTO.getFirstName())
                .lastName(registerRequestDTO.getLastName())
                .login(registerRequestDTO.getLogin())
                .password(passwordEncoder.encode(registerRequestDTO.getPassword()))
                .role(Role.valueOf(registerRequestDTO.getRole()))
                .temporaryCredentials(true)
                .active(true)
                .build();

        User savedUser = userRepository.save(user);
        log.info("User registered successfully: personId={}, role={}", savedUser.getPersonId(), savedUser.getRole());
        return savedUser;
    }

    //login user - returns user data and tokens separately for cookie setting
    public LoginResponseDTO login(LoginRequestDTO loginRequestDTO) {
        log.info("Logging in user: login={}", loginRequestDTO.getLogin());

        //find user
        User user = userRepository.findByLogin(loginRequestDTO.getLogin())
                .orElseThrow(() -> {
                    log.warn("Login failed: user not found - login={}", loginRequestDTO.getLogin());
                    return new InvalidCredentialsException("Invalid login or password");
                });

        //check password
        if (!passwordEncoder.matches(loginRequestDTO.getPassword(), user.getPassword())) {
            log.warn("Login failed: invalid password - login={}", loginRequestDTO.getLogin());
            throw new InvalidCredentialsException("Invalid login or password");
        }
        //check is active
        if (!user.isActive()) {
            log.warn("Login failed: user is inactive - personId={}", user.getPersonId());
            throw new InvalidCredentialsException("User account is inactive");
        }
        //renew last login
        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        log.info("Login successful: personId={}, role={}", user.getPersonId(), user.getRole());

        // Return only user metadata (tokens will be set in cookies by controller)
        return LoginResponseDTO.builder()
                .personId(user.getPersonId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole().name())
                .temporaryCredentials(user.isTemporaryCredentials())
                .build();
    }

    //generate tokens for user (called by controller to set cookies)
    public String[] generateTokens(String personId) {
        User user = userRepository.findByPersonId(personId)
                .orElseThrow(() -> new InvalidCredentialsException("User not found"));
        
        String accessToken = jwtService.generateAccessToken(
                user.getPersonId(),
                user.getRole().name(),
                user.getLogin()
        );
        String refreshToken = jwtService.generateRefreshToken(user.getPersonId());
        
        return new String[]{accessToken, refreshToken};
    }

    //token validation
    public TokenResponseDTO validateToken(String token) {
        try {
            if (jwtService.validateToken(token)) {
                String personId = jwtService.extractPersonId(token);
                String role = jwtService.extractRole(token);

                return TokenResponseDTO.builder()
                        .valid(true)
                        .personId(personId)
                        .role(Role.valueOf(role))
                        .message("Token is valid")
                        .build();
            } else {
                return TokenResponseDTO.builder()
                        .valid(false)
                        .message("Token is expired or invalid")
                        .build();
            }
        } catch (Exception e) {
            log.error("Token validation failed: {}", e.getMessage());
            return TokenResponseDTO.builder()
                    .valid(false)
                    .message("Token validation failed: " + e.getMessage())
                    .build();
        }
    }

    //refresh token - returns new access token only
    public String refreshToken(String refreshToken) {
        log.info("Refresh token attempt");

        //validate refresh token
        if (!jwtService.validateToken(refreshToken)) {
            throw new InvalidCredentialsException("Invalid or expired refresh token");
        }
        //check token type
        String tokenType = jwtService.extractTokenType(refreshToken);
        if(!"REFRESH".equals(tokenType)){
            throw new InvalidCredentialsException("Invalid token type");
        }
        //extract personId
        String personId = jwtService.extractPersonId(refreshToken);

        //find user
        User user = userRepository.findByPersonId(personId)
                .orElseThrow(() -> new InvalidCredentialsException("User not found"));

        //generate new access token
        String newAccessToken = jwtService.generateAccessToken(
                user.getPersonId(),
                user.getRole().name(),
                user.getLogin()
        );
        log.info("Token refreshed successfully: personId={}", user.getPersonId());

        return newAccessToken;
    }

    //get user info by personId
    public User getUserByPersonId(String personId) {
        return userRepository.findByPersonId(personId)
                .orElseThrow(() -> new InvalidCredentialsException("User not found"));
    }
    //change password
    public void changePassword(ChangePasswordRequestDTO changePasswordRequestDTO) {
        log.info("Change password attempt: login={}", changePasswordRequestDTO.getCurrentLogin());

        //find user
        User user = userRepository.findByLogin(changePasswordRequestDTO.getCurrentLogin())
                .orElseThrow(() -> new InvalidCredentialsException("User not found"));

        //check old password
        if (!passwordEncoder.matches(changePasswordRequestDTO.getOldPassword(), user.getPassword())) {
            log.warn("Change password failed: invalid old password - personId={}", user.getPersonId());
            throw new InvalidCredentialsException("Invalid old password");
        }

        //check new login(if changed)
        if (!changePasswordRequestDTO.getNewLogin().equals(changePasswordRequestDTO.getCurrentLogin())) {
            if (userRepository.existsByLogin(changePasswordRequestDTO.getNewLogin())) {
                throw new UserAlreadyExistsException("Login '" + changePasswordRequestDTO.getNewLogin() + "' is already taken");
            }
            user.setLogin(changePasswordRequestDTO.getNewLogin());
        }
        //renew password
        user.setPassword(passwordEncoder.encode(changePasswordRequestDTO.getNewPassword()));
        user.setTemporaryCredentials(false);
        userRepository.save(user);
        log.info("Password changed successfully: personId={}", user.getPersonId());
    }
}

