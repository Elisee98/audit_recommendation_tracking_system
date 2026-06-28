package auca.ac.rw.audit.repository;

import auca.ac.rw.audit.model.SignupRequest;
import auca.ac.rw.audit.model.SignupRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SignupRequestRepository extends JpaRepository<SignupRequest, Long> {

    boolean existsByEmailAndStatus(String email, SignupRequestStatus status);

    boolean existsByUserIdAndStatus(String userId, SignupRequestStatus status);

    List<SignupRequest> findByStatus(SignupRequestStatus status);

    Optional<SignupRequest> findByEmail(String email);
}
