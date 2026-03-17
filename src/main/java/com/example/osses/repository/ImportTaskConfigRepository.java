package com.example.osses.repository;

import com.example.osses.entity.ImportTaskConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ImportTaskConfigRepository extends JpaRepository<ImportTaskConfig, Long> {

    List<ImportTaskConfig> findAllByEnabledTrue();
}
