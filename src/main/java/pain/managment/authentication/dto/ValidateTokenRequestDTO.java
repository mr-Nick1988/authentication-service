package pain.managment.authentication.dto;


import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class ValidateTokenRequestDTO {
    @NotBlank(message = "Token is required")
    private String token;
}
