package com.lab.orgfinanceiro.repository;

import com.lab.orgfinanceiro.domain.Settings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettingsRepository extends JpaRepository<Settings, Long> {}
