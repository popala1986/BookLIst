package pl.booklist.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * A user account. Every book belongs to exactly one user.
 */
@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    /**
     * Password hash (BCrypt via Spring Security's delegating encoder), never the plain password.
     */
    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.USER;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /**
     * Chosen look of the app. Empty for accounts that never chose one (they get {@link Theme#DEFAULT}).
     */
    @Convert(converter = ThemeConverter.class)
    @Column(length = 20)
    private Theme theme;

    public AppUser() {
    }

    public AppUser(String username, String password, Role role) {
        this.username = username;
        this.password = password;
        this.role = role;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Theme getTheme() {
        return theme == null ? Theme.DEFAULT : theme;
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
    }
}
