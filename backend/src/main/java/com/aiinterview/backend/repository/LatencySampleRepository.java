package com.aiinterview.backend.repository;

import com.aiinterview.backend.entity.LatencySample;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LatencySampleRepository extends JpaRepository<LatencySample, Long> {}
