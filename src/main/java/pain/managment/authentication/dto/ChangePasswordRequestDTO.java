package pain.managment.authentication.dto;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;

@Getter
public class ChangePasswordRequestDTO {
    @NotBlank(message = "Current login is required")
    private String currentLogin;

    @NotBlank(message = "Old password is required")
    private String oldPassword;

    @NotBlank(message = "New login is required")
    @Size(min = 3, max = 50, message = "New login must be between 3 and 50 characters")
    private String newLogin;

    @NotBlank(message = "New password is required")
    @Size(min = 6, max = 100, message = "New password must be between 6 and 100 characters")
    private String newPassword;

}
