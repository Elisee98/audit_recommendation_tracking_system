package com.rra.auth.repository;

import java.util.List;
import java.util.Optional;

import com.rra.auth.model.SignupRequest;
import com.rra.auth.model.SignupRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SignupRequestRepository extends JpaRepository<SignupRequest, Long> {
    boolean existsByEmailAndStatus(String email, SignupRequestStatus status);

    boolean existsByUserIdAndStatus(String userId, SignupRequestStatus status);

    List<SignupRequest> findByStatus(SignupRequestStatus status);

    Optional<SignupRequest> findByEmail(String email);
}