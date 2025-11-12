package pain.managment.authentication.entity;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import pain.managment.authentication.enums.Role;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false,unique = true)
    private String personId;//document id(passport,etc)
    @Column(nullable = false)
    private String firstName;
    @Column(nullable = false)
    private String lastName;

    @Setter
    @Column(nullable = false,unique = true)
    private String login;
    @Setter
    @Column(nullable = false)
    private String password;//(Bcrypt)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;
    @Setter
    @Column(nullable = false)
    private boolean temporaryCredentials = true;
    @Column(nullable = false)
    private boolean active = true;
    @CreationTimestamp
    private LocalDateTime createdAt;
    @Setter
    private LocalDateTime lastLoginAt;
}
