package com.taskmanager.repository;

import com.taskmanager.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    // Spring Data generates the SQL from the method name:
    // SELECT COUNT(*) > 0 FROM users WHERE email = ?
    boolean existsByEmail(String email);

    // ... WHERE email = ? AND id <> ?   (used on update: "is the email taken by someone else?")
    boolean existsByEmailAndIdNot(String email, Long id);
}
