package com.silviosanto.reviewManager.repository;

import com.silviosanto.reviewManager.model.Genre;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GenreRepository extends JpaRepository<Genre,Long> {
}
