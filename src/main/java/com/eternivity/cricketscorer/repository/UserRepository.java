package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, String> {
}
