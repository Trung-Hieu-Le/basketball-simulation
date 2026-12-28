package com.basketballsim.repo;

import com.basketballsim.domain.Referee;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Referees are soft-deleted (deleted_at); the pool used for new games only contains active ones. */
public interface RefereeRepository extends JpaRepository<Referee, Long> {

    List<Referee> findAllByOrderByNameAsc();

    List<Referee> findAllByDeletedAtIsNullOrderByNameAsc();

    List<Referee> findAllByDeletedAtIsNotNullOrderByNameAsc();

    long countByDeletedAtIsNull();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
