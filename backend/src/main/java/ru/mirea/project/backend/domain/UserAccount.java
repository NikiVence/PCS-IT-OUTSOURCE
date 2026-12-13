package ru.mirea.project.backend.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "users")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String username;

    @Column(name = "full_name")
    private String fullName;

    private String email;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "role", columnDefinition = "user_role")
    private UserRole role;

    @Column(name = "password_hash")
    private String passwordHash;

    private boolean active;

    @Column(name = "must_change_password")
    private boolean mustChangePassword;

    protected UserAccount() {
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Integer getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public UserRole getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public static UserAccount createAdmin(String username, String fullName,
                                          String email, String passwordHash) {
        UserAccount account = new UserAccount();
        account.username = username;
        account.fullName = fullName;
        account.email = email;
        account.passwordHash = passwordHash;
        account.role = UserRole.ADMIN;
        account.active = true;
        account.mustChangePassword = false;
        return account;
    }

    public String getEmail() { return email; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public void setPasswordHash(String value) { passwordHash = value; }
    public void setMustChangePassword(boolean value) { mustChangePassword = value; }
    public void updateProfile(String username, String fullName, String email, UserRole role, boolean active) {
        this.username = username;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.active = active;
    }
    public static UserAccount create(String username, String fullName, String email,
                                     UserRole role, String hash) {
        UserAccount account = createAdmin(username, fullName, email, hash);
        account.role = role;
        account.mustChangePassword = true;
        return account;
    }
}
