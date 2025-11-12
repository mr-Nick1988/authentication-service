package pain.managment.authentication.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class LoginRequestDTO {
    @NotNull(message = "Login is required")
    private String login;
    @NotNull(message = "Password is required")
    private String password;
}
