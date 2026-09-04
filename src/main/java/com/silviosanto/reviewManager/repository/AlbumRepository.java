package com.silviosanto.reviewManager.repository;

import com.silviosanto.reviewManager.model.Album;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlbumRepository extends JpaRepository<Album,Long> {
}
