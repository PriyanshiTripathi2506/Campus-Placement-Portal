package com.uttam.placement_system.repository;

import com.uttam.placement_system.model.Notice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NoticeRepository extends JpaRepository<Notice, Long> {

    // Get all notices, newest first
    List<Notice> findAllByOrderByCreatedAtDesc();

    // Get notices for a specific company (for students who applied there)
    @Query("SELECT n FROM Notice n LEFT JOIN FETCH n.company LEFT JOIN FETCH n.postedBy " +
            "WHERE n.company IS NULL OR n.company.id IN :companyIds " +
            "ORDER BY n.createdAt DESC")
    List<Notice> findNoticesForStudent(List<Long> companyIds);

    // Get all notices with company and tpo eagerly loaded
    @Query("SELECT n FROM Notice n LEFT JOIN FETCH n.company LEFT JOIN FETCH n.postedBy ORDER BY n.createdAt DESC")
    List<Notice> findAllWithDetails();
}