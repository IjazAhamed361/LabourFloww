package com.example.demo.advance;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AdvanceRepository extends JpaRepository<SalaryAdvanceRequest, Long> {

    @Query("SELECT a FROM SalaryAdvanceRequest a JOIN FETCH a.worker " +
           "WHERE a.worker.id = :workerId ORDER BY a.requestedAt DESC")
    List<SalaryAdvanceRequest> findByWorkerIdOrderByRequestedAtDesc(@Param("workerId") Long workerId);

    /** Check if a worker has any outstanding (non-repaid) advance — eligibility gate */
    boolean existsByWorkerIdAndStatusIn(Long workerId, List<AdvanceStatus> statuses);
}
