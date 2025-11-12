package pain.managment.authentication.dto;


import lombok.Builder;
import lombok.Getter;
import pain.managment.authentication.enums.Role;

@Getter
@Builder
public class TokenResponseDTO {
    private boolean valid;
    private String personId;
    private Role role;
    private String message;

}
