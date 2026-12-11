package com.example.pawnshop.repository;

import com.example.pawnshop.model.Pledge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Sort;

import java.util.List;

public interface PledgeRepository extends JpaRepository<Pledge, Long> {

    List<Pledge> findByNameContainingIgnoreCaseOrCategoryContainingIgnoreCase(
            String name, String category, Sort sort);
}