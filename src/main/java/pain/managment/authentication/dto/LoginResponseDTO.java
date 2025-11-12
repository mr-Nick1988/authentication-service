package pain.managment.authentication.dto;


import lombok.Builder;
import lombok.Getter;
import pain.managment.authentication.enums.Role;

@Getter
@Builder
public class LoginResponseDTO {
    // Tokens are now stored in HttpOnly cookies, not in response body
    private String personId;
    private String firstName;
    private String lastName;
    private String role;
    private boolean temporaryCredentials;
}
