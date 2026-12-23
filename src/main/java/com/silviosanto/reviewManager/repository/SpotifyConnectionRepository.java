package com.silviosanto.reviewManager.repository;

import com.silviosanto.reviewManager.model.SpotifyConnection;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpotifyConnectionRepository extends JpaRepository<SpotifyConnection, Long> {
}
