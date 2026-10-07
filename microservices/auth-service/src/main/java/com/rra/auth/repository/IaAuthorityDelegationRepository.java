package com.rra.auth.repository;
import java.time.LocalDateTime; import java.util.List;
import com.rra.auth.model.IaAuthorityDelegation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface IaAuthorityDelegationRepository extends JpaRepository<IaAuthorityDelegation,Long> {
 List<IaAuthorityDelegation> findByActiveTrue();
 @Query("select d from IaAuthorityDelegation d where d.delegateEmail = :email and d.authority = :authority and d.active = true and (d.validUntil is null or d.validUntil > :now)")
 List<IaAuthorityDelegation> findActive(@Param("email") String email,@Param("authority") String authority,@Param("now") LocalDateTime now);
}
