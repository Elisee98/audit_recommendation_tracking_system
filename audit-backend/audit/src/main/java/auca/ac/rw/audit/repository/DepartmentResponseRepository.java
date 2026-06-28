package auca.ac.rw.audit.repository;

import auca.ac.rw.audit.model.DepartmentResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DepartmentResponseRepository extends JpaRepository<DepartmentResponse, Long> {
    List<DepartmentResponse> findByRecommendationId(Long recommendationId);
    Optional<DepartmentResponse> findByRecommendationIdAndStatus(Long recommendationId, DepartmentResponse.ResponseStatus status);
    List<DepartmentResponse> findByStatus(DepartmentResponse.ResponseStatus status);
}
